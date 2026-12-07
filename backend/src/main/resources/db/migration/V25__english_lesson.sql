create table eng_note (
    id          uuid primary key,
    body        text not null,
    status      varchar(12) not null check (status in ('processing', 'done', 'failed', 'empty')),
    created_at  timestamptz not null default now()
);

create index idx_eng_note_created on eng_note (created_at desc);

create table eng_lesson (
    id           uuid primary key,
    note_id      uuid not null references eng_note (id) on delete cascade,
    position     int not null,
    topic        varchar(300) not null,
    status       varchar(10) not null check (status in ('pending', 'ready')),
    explanation  text,
    formula      text,
    tips         text,
    examples     text,
    created_at   timestamptz not null default now()
);

create index idx_eng_lesson_note on eng_lesson (note_id, position);

create table eng_question (
    id             uuid primary key,
    lesson_id      uuid not null references eng_lesson (id) on delete cascade,
    position       int not null,
    prompt         text not null,
    options        text not null,
    correct_index  int not null check (correct_index between 0 and 3),
    explanation    text not null
);

create index idx_eng_question_lesson on eng_question (lesson_id, position);
