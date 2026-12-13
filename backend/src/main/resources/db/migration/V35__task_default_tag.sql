-- The tags the task page filters by when it opens. Empty means every task. Shared by every device;
-- deleting a tag takes it out of the set.
create table task_default_tag (
    option_id   uuid primary key references task_option (id) on delete cascade
);
