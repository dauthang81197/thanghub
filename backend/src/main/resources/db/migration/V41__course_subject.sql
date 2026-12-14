-- subjects (môn học) sit above the parent courses; the courses made so far all go into one for TOEIC English
create table crs_subject (
    id         uuid primary key,
    name       varchar(100) not null,
    created_at timestamptz not null
);
create unique index crs_subject_name_key on crs_subject (lower(name));

alter table crs_course add column subject_id uuid references crs_subject (id);
create index crs_course_subject_idx on crs_course (subject_id);

insert into crs_subject (id, name, created_at) values (gen_random_uuid(), 'Tiếng Anh TOEIC', now());

update crs_course set subject_id = (select id from crs_subject where name = 'Tiếng Anh TOEIC') where parent_id is null;
