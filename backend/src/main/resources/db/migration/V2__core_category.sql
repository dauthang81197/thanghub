create table core_category (
    id          uuid primary key,
    name        varchar(100) not null,
    created_at  timestamptz not null default now()
);

create unique index uq_core_category_name on core_category (lower(name));
