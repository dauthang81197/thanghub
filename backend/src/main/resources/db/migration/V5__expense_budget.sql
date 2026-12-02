-- A budget row means "from this month on". A null amount cancels the budget from that month.
-- category_id null is the budget for the whole month.
create table expense_budget (
    id             uuid primary key,
    category_id    uuid references core_category (id),
    effective_from date not null check (extract(day from effective_from) = 1),
    amount         numeric(14, 2) check (amount is null or amount > 0),
    created_at     timestamptz not null default now()
);

create unique index ux_expense_budget_scope_month
    on expense_budget (coalesce(category_id, '00000000-0000-0000-0000-000000000000'::uuid), effective_from);

-- An alert the owner hid. Keyed by month, scope ('total' or a category id) and level, so a
-- higher level or a new month is a different key and shows again.
create table expense_alert_dismissal (
    id         uuid primary key,
    month      varchar(7) not null,
    scope      varchar(40) not null,
    level      varchar(10) not null check (level in ('near', 'over')),
    created_at timestamptz not null default now(),
    unique (month, scope, level)
);
