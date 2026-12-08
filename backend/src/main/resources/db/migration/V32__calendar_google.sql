-- the owner's one Google Calendar connection; the refresh token is stored encrypted
create table cal_google_account (
    id            smallint primary key check (id = 1),
    refresh_token text not null,
    broken        boolean not null default false,
    connected_at  timestamptz not null
);

-- one-time values that tie Google's redirect back to a connect the owner started
create table cal_google_state (
    state      varchar(64) primary key,
    expires_at timestamptz not null
);

-- what has been sent: no foreign key, a row must outlive its event so the deletion can be sent too
create table cal_google_link (
    event_id    uuid primary key,
    pushed_hash varchar(64) not null
);
