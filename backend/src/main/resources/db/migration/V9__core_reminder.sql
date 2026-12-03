create table core_reminder (
    id                  uuid primary key,
    source_type         varchar(40) not null,
    source_id           uuid not null,
    title               varchar(300) not null,
    event_at            timestamptz not null,
    -- when it should have shown; never changes, so on-time rate can be read from the data
    due_at              timestamptz not null,
    -- when to show it next (moves on snooze)
    next_at             timestamptz not null,
    delivered_at        timestamptz,
    first_delivered_at  timestamptz,
    seen_at             timestamptz,
    created_at          timestamptz not null
);

create index idx_core_reminder_pending on core_reminder (next_at) where delivered_at is null and seen_at is null;
create index idx_core_reminder_source on core_reminder (source_type, source_id);
