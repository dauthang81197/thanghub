-- Facebook pages the owner looks after. Nothing is read from Facebook; these are notes kept here.
create table fb_page (
    id         uuid primary key,
    name       varchar(100) not null,
    url        varchar(500),
    note       varchar(5000),
    created_at timestamptz not null
);
create unique index fb_page_name_key on fb_page (lower(name));

-- A task may belong to a page. Deleting the page leaves the task.
alter table task_item add column fb_page_id uuid references fb_page (id) on delete set null;
