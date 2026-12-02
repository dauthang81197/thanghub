create table expense_entry (
    id           uuid primary key,
    kind         varchar(10) not null check (kind in ('expense', 'income')),
    amount       numeric(14, 2) not null check (amount > 0),
    currency     varchar(3) not null default 'VND',
    occurred_on  date not null,
    category_id  uuid not null references core_category (id),
    note         varchar(500),
    created_at   timestamptz not null default now()
);

create index idx_expense_entry_occurred_on on expense_entry (occurred_on);
