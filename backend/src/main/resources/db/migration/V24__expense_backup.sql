-- Which backup file exists for which day. The files themselves are on R2.
create table expense_backup (
    day         date         primary key,
    object_key  varchar(200) not null,
    fingerprint varchar(64)  not null,
    created_at  timestamptz  not null,
    size_bytes  bigint       not null,
    entries     integer      not null
);
