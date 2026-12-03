-- Values of every choice column are data, so they can be edited later. `property` names the column.
create table task_option (
    id          uuid primary key,
    property    varchar(40) not null,
    name        varchar(50) not null,
    color       varchar(10) not null,
    position    int not null,
    done        boolean not null default false
);

create unique index uq_task_option_name on task_option (property, lower(name));

create table task_item (
    id              uuid primary key,
    title           varchar(300) not null default '',
    description     varchar(5000),
    status_id       uuid not null references task_option (id),
    priority_id     uuid references task_option (id),
    effort_id       uuid references task_option (id),
    type_id         uuid references task_option (id),
    start_at        timestamptz,
    start_has_time  boolean not null default false,
    due_at          timestamptz,
    due_has_time    boolean not null default false,
    created_at      timestamptz not null
);

create table task_item_tag (
    task_id     uuid not null references task_item (id) on delete cascade,
    option_id   uuid not null references task_option (id),
    primary key (task_id, option_id)
);

-- One row per task ever created; deleting a task leaves it, so the days with new tasks stay countable.
create table task_creation (
    task_id     uuid primary key,
    created_at  timestamptz not null
);

insert into task_option (id, property, name, color, position, done) values
    ('019b0000-0000-7000-8000-000000000001', 'status', 'Not started', 'gray', 1, false),
    ('019b0000-0000-7000-8000-000000000002', 'status', 'In progress', 'blue', 2, false),
    ('019b0000-0000-7000-8000-000000000003', 'status', 'Done', 'green', 3, true),
    ('019b0000-0000-7000-8000-000000000004', 'priority', 'Low', 'green', 1, false),
    ('019b0000-0000-7000-8000-000000000005', 'priority', 'Medium', 'amber', 2, false),
    ('019b0000-0000-7000-8000-000000000006', 'priority', 'High', 'pink', 3, false),
    ('019b0000-0000-7000-8000-000000000007', 'effort', 'Small', 'green', 1, false),
    ('019b0000-0000-7000-8000-000000000008', 'effort', 'Medium', 'amber', 2, false),
    ('019b0000-0000-7000-8000-000000000009', 'effort', 'Large', 'pink', 3, false),
    ('019b0000-0000-7000-8000-00000000000a', 'type', 'Feature request', 'green', 1, false);
