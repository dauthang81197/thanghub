create table eng_vocab_note (
    id          uuid primary key,
    body        text not null,
    status      varchar(12) not null check (status in ('processing', 'done', 'failed', 'empty')),
    created_at  timestamptz not null default now()
);

create table eng_card (
    id          uuid primary key,
    note_id     uuid not null references eng_vocab_note (id) on delete cascade,
    word        varchar(200) not null,
    meaning     varchar(500) not null,
    example     varchar(1000) not null,
    created_at  timestamptz not null default now()
);

create index idx_eng_card_note on eng_card (note_id);
create index idx_eng_card_created on eng_card (created_at desc);
