-- Savings goals with the amounts the owner set aside (their own record, not income or expense entries).
create table expense_goal (
    id         uuid primary key,
    name       varchar(100) not null,
    target     numeric(14, 2) not null check (target > 0),
    deadline   date,
    created_at timestamptz not null default now()
);

create table expense_goal_deposit (
    id         uuid primary key,
    goal_id    uuid not null references expense_goal (id) on delete cascade,
    amount     numeric(14, 2) not null check (amount > 0),
    created_at timestamptz not null default now()
);

create index idx_expense_goal_deposit_goal on expense_goal_deposit (goal_id);

-- Wanted income for a month, "from this month on"; a null amount cancels it (like expense_budget).
create table expense_income_target (
    id             uuid primary key,
    effective_from date not null unique check (extract(day from effective_from) = 1),
    amount         numeric(14, 2) check (amount is null or amount > 0),
    created_at     timestamptz not null default now()
);
