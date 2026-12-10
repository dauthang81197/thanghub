create table crs_course (
    id           uuid primary key,
    title        varchar(200) not null,
    level        varchar(60),
    description  text,
    cover_key    varchar(200),
    created_at   timestamptz not null
);

create table crs_lesson (
    id              uuid primary key,
    course_id       uuid not null references crs_course (id) on delete cascade,
    position        int not null,
    title           varchar(200) not null,
    video_key       varchar(200),
    video_name      varchar(255),
    video_size      bigint,
    exercise_title  varchar(300),
    exercise_text   text,
    created_at      timestamptz not null
);

create index idx_crs_lesson_course on crs_lesson (course_id, position);

create table crs_attempt (
    id          uuid primary key,
    lesson_id   uuid not null references crs_lesson (id) on delete cascade,
    score       int not null,
    total       int not null,
    answers     text not null,
    created_at  timestamptz not null
);

create index idx_crs_attempt_lesson on crs_attempt (lesson_id, created_at);
