create table book_book (
    id          uuid primary key,
    title       varchar(300) not null,
    author      varchar(200),
    status      varchar(10) not null default 'want' check (status in ('want', 'reading', 'done')),
    note        text,
    created_at  timestamptz not null default now()
);

create index idx_book_book_status on book_book (status);
