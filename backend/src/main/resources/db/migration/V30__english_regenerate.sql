alter table eng_lesson add column regenerating boolean not null default false;
alter table eng_lesson add column version int not null default 0;
