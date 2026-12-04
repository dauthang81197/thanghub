-- One row per exchange: what the owner sent and what the assistant answered.
create table expense_chat_message (
    id          uuid primary key,
    text        varchar(2000),
    image       bytea,
    image_type  varchar(20),
    reply       varchar(2000) not null,
    entry_ids   text not null default '',
    created_at  timestamptz not null
);

create index idx_expense_chat_message_created on expense_chat_message (created_at desc, id desc);
