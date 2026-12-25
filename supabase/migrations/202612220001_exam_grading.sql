-- Install in one transaction. Old clients that write their own grades must be updated.
begin;
set local lock_timeout = '4s';

alter table public.room_participants add column if not exists exam_started_at timestamptz;
alter table public.submissions add column if not exists graded_room_id bigint;
alter table public.submissions add column if not exists grading_teacher_id uuid;
update public.submissions s set grading_teacher_id=e.teacher_id
from public.exams e where e.id=s.exam_id and s.grading_teacher_id is null;
update public.submissions s set grading_teacher_id=h.teacher_id
from public.exam_room_sessions h join public.exam_room_result_students rs on rs.session_id=h.id
where s.exam_id is null and s.grading_teacher_id is null and rs.submission_id=s.id
    and rs.student_id=s.student_id::text and s.room_code=h.room_code;
create unique index if not exists one_grade_per_room
    on public.submissions(graded_room_id, student_id) where graded_room_id is not null;

-- Only exam owners can read the answer bank. Students get a separate projection.
do $migration$
declare t text;
begin
    foreach t in array array['exams','exam_rooms','questions','options','room_participants',
        'submissions','submission_answers','exam_room_sessions','exam_room_result_students']
    loop
        execute format('alter table public.%I enable row level security', t);
        execute format('revoke all on public.%I from anon, public', t);
        execute format('revoke truncate, references, trigger on public.%I from authenticated', t);
    end loop;
end $migration$;

create policy exam_read on public.exams for select to authenticated using (true);
create policy exam_owner on public.exams for all to authenticated
    using (teacher_id = (select auth.uid())) with check (teacher_id = (select auth.uid()));

create policy room_read on public.exam_rooms for select to authenticated using (true);
create policy room_owner on public.exam_rooms for all to authenticated
    using (teacher_id = (select auth.uid()))
    with check (teacher_id = (select auth.uid()) and exists
        (select 1 from public.exams e where e.id = exam_id and e.teacher_id = (select auth.uid())));

create policy question_owner on public.questions for all to authenticated using (
    exists (select 1 from public.exams e where e.id = exam_id and e.teacher_id = (select auth.uid())));
create policy option_owner on public.options for all to authenticated using (
    exists (select 1 from public.questions q join public.exams e on e.id = q.exam_id
            where q.id = question_id and e.teacher_id = (select auth.uid())));

create policy participant_read on public.room_participants for select to authenticated using (
    student_id = (select auth.uid())::text or exists (
        select 1 from public.exams e where e.id = exam_id and e.teacher_id = (select auth.uid())));
create policy participant_join on public.room_participants for insert to authenticated with check (
    student_id = (select auth.uid())::text and status in ('WAITING','IN_PROGRESS') and exists (
        select 1 from public.exam_rooms r where r.exam_id = room_participants.exam_id
        and r.room_code = room_participants.room_code and r.status <> 'CLOSED'
        and (r.is_room_open or exists (select 1 from public.room_participants p
            where p.exam_id=r.exam_id and p.room_code=r.room_code and p.student_id=(select auth.uid())::text))));
create policy participant_progress on public.room_participants for update to authenticated
    using (student_id = (select auth.uid())::text and status <> 'SUBMITTED')
    with check (student_id = (select auth.uid())::text and status in ('WAITING','IN_PROGRESS'));
create policy participant_leave on public.room_participants for delete to authenticated
    using (student_id = (select auth.uid())::text and status='WAITING' and exam_started_at is null);
revoke insert,update on public.room_participants from authenticated;
grant insert(exam_id, room_code, student_id, student_email, student_name, status),
      update(exam_id, room_code, student_id, student_email, student_name, status)
      on public.room_participants to authenticated;

-- Snapshots may include the full key. No direct student reads or edits of scored data.
revoke insert,update,delete on public.submissions,public.submission_answers from authenticated;
grant update(review_snapshot,exam_title_snapshot,room_name_snapshot,room_code_snapshot,allow_review_snapshot)
    on public.submissions to authenticated;
create policy teacher_grades on public.submissions for select to authenticated using (
    grading_teacher_id = (select auth.uid()));
create policy teacher_archive on public.submissions for update to authenticated using (
    exists (select 1 from public.exams e where e.id = exam_id and e.teacher_id = (select auth.uid())));
create policy teacher_answers on public.submission_answers for select to authenticated using (
    exists (select 1 from public.submissions s where s.id=submission_id));
create policy report_owner on public.exam_room_sessions for all to authenticated
    using (teacher_id = (select auth.uid())) with check (teacher_id = (select auth.uid()));
create policy report_rows_owner on public.exam_room_result_students for all to authenticated
    using (exists (select 1 from public.exam_room_sessions h where h.id=session_id and h.teacher_id=(select auth.uid())));

create function public.student_exam_questions(p_room_id bigint, p_exam_id bigint, p_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
    uid uuid := auth.uid();
    data jsonb;
begin
    if uid is null or not exists (
        select 1 from public.exam_rooms r join public.exams e on e.id=r.exam_id and e.teacher_id=r.teacher_id
        where r.id=p_room_id and r.exam_id=p_exam_id and r.room_code=p_code and r.is_started and r.status='IN_PROGRESS'
    ) then raise exception 'Room not active' using errcode='42501'; end if;
    update public.room_participants p set exam_started_at=coalesce(p.exam_started_at,now())
        where p.exam_id=p_exam_id and p.room_code=p_code and p.student_id=uid::text and p.status='IN_PROGRESS';
    if not found then raise exception 'Participant required' using errcode='42501'; end if;
    select jsonb_agg(jsonb_build_object('id',q.id,'exam_id',q.exam_id,'content',q.content,
        'order_index',q.order_index,'options',(select jsonb_agg(jsonb_build_object(
            'id',o.id,'question_id',o.question_id,'content',o.content) order by o.id)
            from public.options o where o.question_id=q.id)) order by q.order_index,q.id)
        into data from public.questions q where q.exam_id=p_exam_id;
    return coalesce(data,'[]'::jsonb);
end $$;

create function public.grade_exam(p_room_id bigint, p_exam_id bigint, p_code text, p_answers jsonb, p_leave_count integer default 0)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
    uid uuid := auth.uid();
    r public.exam_rooms%rowtype;
    result public.submissions%rowtype;
    started timestamptz;
    snapshot jsonb;
    total integer;
    hits integer;
    exam_title text;
begin
    if uid is null then raise exception 'Sign in required' using errcode='42501'; end if;
    -- Concurrent retries must return the original grade without rewriting answers.
    perform pg_advisory_xact_lock(hashtextextended(uid::text || ':' || p_room_id::text,0));
    select * into result from public.submissions s where s.graded_room_id=p_room_id
        and s.student_id=uid and s.room_code=p_code and s.exam_id=p_exam_id;
    if found then return to_jsonb(result)-'review_snapshot'; end if;

    select * into r from public.exam_rooms where id=p_room_id and exam_id=p_exam_id
        and room_code=p_code and status='IN_PROGRESS' and is_started for share;
    if not found then raise exception 'Room not active' using errcode='42501'; end if;
    select title into strict exam_title from public.exams where id=p_exam_id and teacher_id=r.teacher_id;
    select p.exam_started_at into started from public.room_participants p
        where p.student_id=uid::text and p.exam_id=p_exam_id and p.room_code=p_code and p.status='IN_PROGRESS' for update;
    if started is null then raise exception 'Start the exam before submitting' using errcode='42501'; end if;

    select count(*) into total from public.questions where exam_id=p_exam_id;
    if total=0 or jsonb_typeof(p_answers) is distinct from 'array'
        or jsonb_array_length(p_answers) <> total then raise exception 'Incomplete exam'; end if;
    -- Use a single server-side question/option join for validation, grade and snapshot.
    with chosen as (
        select (a->>'question_id')::bigint qid, (a->>'selected_option_id')::bigint oid,
            coalesce((a->>'is_flagged')::boolean,false) flagged, pos
        from jsonb_array_elements(p_answers) with ordinality x(a,pos)
    ), marked as (
        select q.id, q.content, c.oid, c.flagged, c.pos,
            coalesce(bool_or(o.id=c.oid and o.is_correct),false) correct,
            jsonb_agg(jsonb_build_object('id',o.id,'content',o.content,'is_correct',o.is_correct) order by o.id) opts
        from chosen c join public.questions q on q.id=c.qid and q.exam_id=p_exam_id
            join public.options o on o.question_id=q.id
        group by q.id,c.oid,c.flagged,c.pos
        having count(*)>=2 and count(*) filter(where o.is_correct)=1
            and (c.oid is null or bool_or(o.id=c.oid))
    )
    select jsonb_agg(jsonb_build_object('question_id',id,'content',content,'order_index',pos,
        'selected_option_id',oid,'is_flagged',flagged,'is_correct',correct,'options',opts) order by pos),
        count(*) filter(where correct) into snapshot,hits from marked having count(distinct id)=total;
    if snapshot is null then raise exception 'Invalid question or option set'; end if;

    insert into public.submissions(grading_teacher_id,exam_id,student_id,graded_room_id,room_code,room_name,status,shuffle_seed,
        started_at,submitted_at,score,total_correct,total_questions,leave_count,exam_title_snapshot,
        room_name_snapshot,room_code_snapshot,allow_review_snapshot,review_snapshot)
    values (r.teacher_id,p_exam_id,uid,p_room_id,p_code,r.room_name,'SUBMITTED',0,started,clock_timestamp(),
        round(10.0*hits/total,1),hits,total,greatest(0,p_leave_count),exam_title,
        r.room_name,p_code,coalesce(r.allow_view_answers,false),snapshot)
    returning * into result;
    insert into public.submission_answers(submission_id,question_id,selected_option_id,is_flagged,is_correct)
    select result.id,(a->>'question_id')::bigint,(a->>'selected_option_id')::bigint,
        (a->>'is_flagged')::boolean,(a->>'is_correct')::boolean from jsonb_array_elements(snapshot) a;
    update public.room_participants set status='SUBMITTED' where exam_id=p_exam_id
        and room_code=p_code and student_id=uid::text;
    return to_jsonb(result)-'review_snapshot';
end $$;

-- History returns no answer payload. A review is always scoped to its owner.
create function public.student_results(p_id bigint default null, p_exam_id bigint default null, p_code text default null)
returns jsonb language sql stable security definer set search_path = '' as $
    with mine as (
        select s.*,to_jsonb(e) exam_info
        from public.submissions s left join public.exams e on e.id=s.exam_id
        where s.student_id=auth.uid() and s.status in ('SUBMITTED','GRADED')
            and (p_id is null or p_id=s.id) and (p_exam_id is null or p_exam_id=s.exam_id)
            and (p_code is null or p_code=s.room_code)
    ), details as (
        select m.*, case when p_id is not null then coalesce(nullif(m.review_snapshot,'[]'::jsonb),(
           select jsonb_agg(jsonb_build_object('question_id',q.id,'content',q.content,
                'selected_option_id',a.selected_option_id,'is_correct',a.is_correct,
                'options',(select jsonb_agg(jsonb_build_object('id',o.id,'content',o.content,'is_correct',o.is_correct)
                        order by o.id) from public.options o where o.question_id=q.id)) order by q.order_index,q.id)
           from public.submission_answers a join public.questions q on q.id=a.question_id
           where a.submission_id=m.id and q.exam_id=m.exam_id
        )) end as review
        from mine m
    )
    select coalesce(jsonb_agg((to_jsonb(d)-'review_snapshot'-'review'-'exam_info'-'grading_teacher_id')
        || jsonb_strip_nulls(jsonb_build_object('exams',d.exam_info, 'allow_review_snapshot',coalesce(d.allow_review_snapshot,false),
            'review_snapshot', case
              when d.review is null then null
              when d.allow_review_snapshot is true then d.review
              else (select jsonb_agg(jsonb_build_object('question_id',q->'question_id','content',q->'content',
                'selected_option_id',q->'selected_option_id','options',(
                  select jsonb_agg(jsonb_build_object('id',o->'id','content',o->'content') order by j)
                  from jsonb_array_elements(q->'options') with ordinality oo(o,j)
                )) order by i) from jsonb_array_elements(d.review) with ordinality qq(q,i))
            end)) order by d.submitted_at desc), '[]'::jsonb)
    from details d;
$;

-- PostgREST upserts repeat the key columns. A rejoin may not move an existing attempt.
create function public.keep_participant_identity() returns trigger language plpgsql set search_path='' as $$
begin
    if row(new.student_id,new.exam_id,new.room_code) is distinct from row(old.student_id,old.exam_id,old.room_code)
        then raise exception 'Participant identity cannot be changed'; end if;
    return new;
end $$;
create trigger keep_participant_identity before update on public.room_participants
    for each row execute function public.keep_participant_identity();

revoke all on function public.keep_participant_identity() from public,anon,authenticated;
revoke all on function public.student_exam_questions(bigint,bigint,text),
    public.grade_exam(bigint,bigint,text,jsonb,integer), public.student_results(bigint,bigint,text) from public,anon;
grant execute on function public.student_exam_questions(bigint,bigint,text),
    public.grade_exam(bigint,bigint,text,jsonb,integer), public.student_results(bigint,bigint,text) to authenticated;
notify pgrst, 'reload schema';
commit;
