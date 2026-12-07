alter table eng_lesson add column regenerating boolean not null default false;
alter table eng_lesson add column version int not null default 0;
-- a lesson passed before task_done_at existed has had its task finished already
update eng_lesson set task_done_at = passed_at where passed_at is not null and task_id is not null;
