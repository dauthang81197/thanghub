alter table eng_lesson add column task_done_at timestamptz;
-- a lesson passed before this column existed has had its task finished already
update eng_lesson set task_done_at = passed_at where passed_at is not null and task_id is not null;
