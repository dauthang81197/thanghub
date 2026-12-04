-- The chat moves from the expense module to the whole app (AD-3: core_ prefix).
alter table expense_chat_message rename to core_chat_message;
alter index idx_expense_chat_message_created rename to idx_core_chat_message_created;
alter table core_chat_message alter column reply type text;
alter table core_chat_message
    add column actions     text not null default '[]',
    add column status      varchar(10) not null default 'none'
        check (status in ('none', 'pending', 'done', 'cancelled', 'failed')),
    add column status_note varchar(500);

-- Old exchanges keep what they recorded, as lines under the reply.
update core_chat_message m
set reply = m.reply || coalesce((
    select string_agg(E'\n• ' || case e.kind when 'income' then 'Thu ' else 'Chi ' end
               || trunc(e.amount)::text || ' ₫, ' || c.name || ', ' || to_char(e.occurred_on, 'DD/MM/YYYY'), ''
               order by e.created_at, e.id)
    from expense_entry e
    join core_category c on c.id = e.category_id
    where position(e.id::text in m.entry_ids) > 0), '');

alter table core_chat_message drop column entry_ids;

-- Analysis queries: a role that sees only the views modules put in schema ai. It gets a password (and login)
-- from the application at start-up, when one is configured.
create schema ai;

do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'thanghub_ro') then
        create role thanghub_ro nologin;
    end if;
end
$$;

alter role thanghub_ro set default_transaction_read_only = on;
alter role thanghub_ro set statement_timeout = '5s';
grant usage on schema ai to thanghub_ro;
