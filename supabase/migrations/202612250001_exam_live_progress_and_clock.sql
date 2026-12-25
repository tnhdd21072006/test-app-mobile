begin;

alter table public.room_participants
    add column if not exists current_question_index integer not null default 0,
    add column if not exists answered_count integer not null default 0,
    add column if not exists flagged_count integer not null default 0,
    add column if not exists progress_updated_at timestamptz;

create or replace function public.student_exam_context(p_exam_id bigint, p_room_code text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    uid uuid := auth.uid();
    participant public.room_participants%rowtype;
    minutes integer;
begin
    if uid is null then raise exception 'Sign in required' using errcode='42501'; end if;
    select p.* into participant
    from public.room_participants p
    where p.student_id=uid::text and p.exam_id=p_exam_id and p.room_code=p_room_code
      and p.status='IN_PROGRESS' and p.exam_started_at is not null;
    if not found then raise exception 'Exam has not started for this participant' using errcode='42501'; end if;
    select r.duration_minutes into strict minutes from public.exam_rooms r
    where r.exam_id=p_exam_id and r.room_code=p_room_code and r.status <> 'CLOSED';
    return jsonb_build_object(
        'started_at', participant.exam_started_at,
        'server_now', clock_timestamp(),
        'duration_minutes', minutes
    );
end;
$$;

create or replace function public.update_exam_progress(
    p_exam_id bigint,
    p_room_code text,
    p_current_question_index integer,
    p_answered_count integer,
    p_flagged_count integer
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare uid uuid := auth.uid();
begin
    if uid is null then raise exception 'Sign in required' using errcode='42501'; end if;
    update public.room_participants p
    set current_question_index=greatest(0,least(p_current_question_index,10000)),
        answered_count=greatest(0,least(p_answered_count,10000)),
        flagged_count=greatest(0,least(p_flagged_count,10000)),
        progress_updated_at=clock_timestamp()
    where p.student_id=uid::text and p.exam_id=p_exam_id and p.room_code=p_room_code
      and p.status='IN_PROGRESS';
    if not found then raise exception 'Active participant not found' using errcode='42501'; end if;
end;
$$;

revoke all on function public.student_exam_context(bigint,text) from public, anon;
revoke all on function public.update_exam_progress(bigint,text,integer,integer,integer) from public, anon;
grant execute on function public.student_exam_context(bigint,text) to authenticated;
grant execute on function public.update_exam_progress(bigint,text,integer,integer,integer) to authenticated;

notify pgrst, 'reload schema';
commit;
