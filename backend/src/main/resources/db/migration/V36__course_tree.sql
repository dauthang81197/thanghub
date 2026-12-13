-- A course now has a parent course, lessons, and parts: the video and the exercise move down to the part.
-- Every course there is keeps its id and cover as a parent, gets one child of the same name, and every old lesson
-- becomes a lesson of that child holding one part with the old lesson's id, so hand-ins keep pointing at it.

alter table crs_course add column parent_id uuid references crs_course (id) on delete cascade;
create index idx_crs_course_parent on crs_course (parent_id);

create temporary table crs_course_map on commit drop as
    select id as parent_id, gen_random_uuid() as child_id from crs_course;

insert into crs_course (id, title, level, description, cover_key, created_at, parent_id)
select m.child_id, c.title, null, null, null, c.created_at, c.id
from crs_course c
join crs_course_map m on m.parent_id = c.id;

alter table crs_lesson rename to crs_part;
alter table crs_part drop constraint crs_lesson_course_id_fkey;
alter table crs_part rename column course_id to lesson_id;
alter table crs_part rename constraint crs_lesson_pkey to crs_part_pkey;
alter index idx_crs_lesson_course rename to idx_crs_part_lesson;

create table crs_lesson (
    id          uuid primary key,
    course_id   uuid not null references crs_course (id) on delete cascade,
    position    int not null,
    title       varchar(200) not null,
    created_at  timestamptz not null
);

create index idx_crs_lesson_course on crs_lesson (course_id, position);

create temporary table crs_lesson_map on commit drop as
    select p.id as part_id, gen_random_uuid() as lesson_id, m.child_id as course_id
    from crs_part p
    join crs_course_map m on m.parent_id = p.lesson_id;

insert into crs_lesson (id, course_id, position, title, created_at)
select lm.lesson_id, lm.course_id, p.position, p.title, p.created_at
from crs_lesson_map lm
join crs_part p on p.id = lm.part_id;

update crs_part p set lesson_id = lm.lesson_id, position = 1
from crs_lesson_map lm
where lm.part_id = p.id;

alter table crs_part add constraint crs_part_lesson_id_fkey
    foreign key (lesson_id) references crs_lesson (id) on delete cascade;

alter table crs_attempt rename column lesson_id to part_id;
alter table crs_attempt rename constraint crs_attempt_lesson_id_fkey to crs_attempt_part_id_fkey;
alter index idx_crs_attempt_lesson rename to idx_crs_attempt_part;
