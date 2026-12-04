-- Columns the owner adds to the task table, what each task holds in them, and which columns are hidden.
create table task_column (
    id          uuid primary key,
    name        varchar(50) not null,
    kind        varchar(10) not null,
    position    int not null
);

create unique index uq_task_column_name on task_column (lower(name));

-- The values of a custom choice column live with the others; deleting the column takes them along.
alter table task_option add column column_id uuid references task_column (id) on delete cascade;

-- One row per filled cell. A checked box is a row with nothing else in it.
create table task_value (
    task_id         uuid not null references task_item (id) on delete cascade,
    column_id       uuid not null references task_column (id) on delete cascade,
    text_value      varchar(5000),
    number_value    numeric(21, 6),
    at_value        timestamptz,
    has_time        boolean not null default false,
    primary key (task_id, column_id)
);

create table task_value_choice (
    task_id     uuid not null references task_item (id) on delete cascade,
    column_id   uuid not null references task_column (id) on delete cascade,
    option_id   uuid not null references task_option (id),
    primary key (task_id, option_id)
);

create index ix_task_value_column on task_value (column_id);
create index ix_task_value_choice_column on task_value_choice (column_id);
create index ix_task_value_choice_option on task_value_choice (option_id);

-- A built-in column by its name in the API, or a custom column by its id. Shared by every device.
create table task_hidden_column (
    column_key  varchar(40) primary key
);
