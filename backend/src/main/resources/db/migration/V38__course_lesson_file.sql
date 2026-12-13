-- A lesson can carry attached documents (PDF and the like) kept on Google Drive; only the file id is stored.
create table crs_lesson_file (
    id          uuid primary key,
    lesson_id   uuid not null references crs_lesson (id) on delete cascade,
    position    int not null,
    title       varchar(200) not null,
    drive_id    varchar(100) not null,
    created_at  timestamptz not null
);

create index idx_crs_lesson_file_lesson on crs_lesson_file (lesson_id, position);
