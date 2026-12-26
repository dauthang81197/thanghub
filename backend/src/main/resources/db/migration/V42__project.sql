-- Projects, each with its strategies, goals and the accounts noted for it.
create table prj_project (
    id          uuid primary key,
    name        varchar(100) not null,
    description varchar(5000),
    created_at  timestamptz not null
);
create unique index prj_project_name_key on prj_project (lower(name));

create table prj_strategy (
    id          uuid primary key,
    project_id  uuid not null references prj_project (id) on delete cascade,
    title       varchar(200) not null,
    description varchar(5000),
    created_at  timestamptz not null
);

create table prj_goal (
    id          uuid primary key,
    project_id  uuid not null references prj_project (id) on delete cascade,
    strategy_id uuid references prj_strategy (id) on delete set null,
    title       varchar(200) not null,
    description varchar(5000),
    due_date    date,
    created_at  timestamptz not null
);

-- Notes of logins. The password is kept as typed; analysis queries have no view of this table.
create table prj_account (
    id          uuid primary key,
    project_id  uuid not null references prj_project (id) on delete cascade,
    name        varchar(100) not null,
    url         varchar(500),
    username    varchar(200),
    password    varchar(500),
    note        varchar(5000),
    created_at  timestamptz not null
);

-- A task may belong to a project, serve one of its goals and use one of its accounts. Deleting any of them
-- leaves the task.
alter table task_item add column project_id uuid references prj_project (id) on delete set null;
alter table task_item add column goal_id uuid references prj_goal (id) on delete set null;
alter table task_item add column account_id uuid references prj_account (id) on delete set null;
