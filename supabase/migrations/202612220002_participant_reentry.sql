begin;
set local lock_timeout='4s';
create schema if not exists exam_private;
revoke all on schema exam_private from public, anon;
grant usage on schema exam_private to authenticated;

-- Check re-entry without recursively evaluating the INSERT policy.
create function exam_private.can_enter(p_exam bigint, p_code text)
returns boolean language sql stable security definer set search_path='' as $$
    select auth.uid() is not null and exists (
        select 1 from public.exam_rooms r
        where r.exam_id=p_exam and r.room_code=p_code and r.status <> 'CLOSED'
          and (r.is_room_open or exists (
              select 1 from public.room_participants p
              where p.exam_id=r.exam_id and p.room_code=r.room_code and p.student_id=auth.uid()::text
          ))
    );
$$;
revoke all on function exam_private.can_enter(bigint,text) from public, anon;
grant execute on function exam_private.can_enter(bigint,text) to authenticated;
alter policy participant_join on public.room_participants with check (
    student_id=(select auth.uid())::text and status in ('WAITING','IN_PROGRESS')
    and exam_private.can_enter(exam_id,room_code));
notify pgrst, 'reload schema';
commit;
