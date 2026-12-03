create table cal_event (
    id            uuid primary key,
    title         varchar(300) not null,
    starts_at     timestamptz not null,
    note          text,
    lead_minutes  integer not null check (lead_minutes in (0, 10, 30, 60, 1440)),
    created_at    timestamptz not null
);

create index idx_cal_event_starts_at on cal_event (starts_at);
