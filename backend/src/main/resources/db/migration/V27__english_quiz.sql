alter table eng_lesson add column passed_at timestamptz;

create table eng_attempt (
    id          uuid primary key,
    lesson_id   uuid not null references eng_lesson (id) on delete cascade,
    score       int not null,
    total       int not null,
    passed      boolean not null,
    answers     text not null,
    created_at  timestamptz not null
);

create index idx_eng_attempt_lesson on eng_attempt (lesson_id, created_at);
