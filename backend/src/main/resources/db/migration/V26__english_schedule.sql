create table eng_session (
    id          uuid primary key,
    day         date not null unique,
    starts_at   timestamptz not null,
    event_id    uuid,
    created_at  timestamptz not null default now()
);

alter table eng_lesson add column session_id uuid references eng_session (id) on delete set null;
alter table eng_lesson add column task_id uuid;

create index idx_eng_lesson_session on eng_lesson (session_id);
