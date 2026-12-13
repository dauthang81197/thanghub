-- the owner's one Google Drive connection, read only; the refresh token is stored encrypted
create table crs_drive_account (
    id            smallint primary key check (id = 1),
    refresh_token text not null,
    broken        boolean not null default false,
    connected_at  timestamptz not null
);

-- one-time values that tie Google's redirect back to a connect the owner started, and the page to return to
create table crs_drive_state (
    state      varchar(64) primary key,
    expires_at timestamptz not null,
    return_to  varchar(300) not null
);
