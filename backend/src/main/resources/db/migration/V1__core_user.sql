create table core_user (
    id          uuid primary key,
    email       varchar(320) not null unique,
    name        varchar(255),
    created_at  timestamptz not null default now()
);

create table core_refresh_token (
    id          uuid primary key,
    user_id     uuid not null references core_user (id),
    token_hash  varchar(64) not null unique,
    expires_at  timestamptz not null,
    revoked     boolean not null default false
);

create index idx_core_refresh_token_user on core_refresh_token (user_id);
