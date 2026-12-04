-- The owner's savings plan: one row of assumptions. Everything shown from it is computed when asked.
create table expense_plan (
    id                  integer primary key check (id = 1),
    salary              numeric(14, 2) not null check (salary >= 0),
    rent                numeric(14, 2) not null check (rent >= 0),
    saving_percent      numeric(5, 2)  not null check (saving_percent between 0 and 100),
    daily_spend         numeric(14, 2) not null check (daily_spend >= 0),
    payday              integer        not null check (payday between 1 and 28),
    balance_date        date           not null,
    total_money         numeric(14, 2) not null check (total_money >= 0),
    savings_balance     numeric(14, 2) not null check (savings_balance >= 0),
    emergency_rent      numeric(14, 2) not null check (emergency_rent >= 0),
    emergency_living    numeric(14, 2) not null check (emergency_living >= 0),
    emergency_months    integer        not null check (emergency_months between 1 and 60),
    emergency_tight     numeric(14, 2) not null check (emergency_tight >= 0),
    emergency_bonus     numeric(14, 2) not null check (emergency_bonus >= 0),
    emergency_tet_spend numeric(14, 2) not null check (emergency_tet_spend >= 0),
    forecast_from       date           not null,
    tet_date            date           not null,
    tet_bonus           numeric(14, 2) not null check (tet_bonus >= 0),
    tet_budget          numeric(14, 2) not null check (tet_budget >= 0),
    notes               varchar(2000)
);

-- Amounts still owed, in the order the owner listed them.
create table expense_plan_due (
    plan_id  integer        not null references expense_plan (id) on delete cascade,
    position integer        not null,
    name     varchar(100)   not null,
    amount   numeric(14, 2) not null check (amount >= 0),
    due_on   date,
    paid     boolean        not null,
    primary key (plan_id, position)
);

-- Categories already taken out of the budget beforehand (rent), so they are not counted as day-to-day spending.
create table expense_plan_excluded (
    plan_id     integer not null references expense_plan (id) on delete cascade,
    category_id uuid    not null references core_category (id),
    primary key (plan_id, category_id)
);

-- Warnings of the plan can be hidden like the budget ones.
alter table expense_alert_dismissal drop constraint expense_alert_dismissal_level_check;
alter table expense_alert_dismissal
    add constraint expense_alert_dismissal_level_check
    check (level in ('near', 'over', 'unusual', 'daymax', 'dayusual', 'pace'));
