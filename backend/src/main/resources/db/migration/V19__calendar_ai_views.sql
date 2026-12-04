-- What analysis queries may read of the calendar and the reminders. Times are given as Vietnam local only, so a
-- query cannot report them in whatever zone its session happens to use.
create view ai.calendar_events as
select id, title, starts_at at time zone 'Asia/Ho_Chi_Minh' as starts_at_vietnam, note, lead_minutes, repeat_kind,
       created_at at time zone 'Asia/Ho_Chi_Minh' as created_at_vietnam
from public.cal_event;

create view ai.reminders as
select id, source_type, title,
       event_at at time zone 'Asia/Ho_Chi_Minh' as event_at_vietnam,
       due_at at time zone 'Asia/Ho_Chi_Minh' as due_at_vietnam,
       delivered_at at time zone 'Asia/Ho_Chi_Minh' as delivered_at_vietnam,
       seen_at at time zone 'Asia/Ho_Chi_Minh' as seen_at_vietnam
from public.core_reminder;

grant select on ai.calendar_events, ai.reminders to thanghub_ro;
