-- What analysis queries may read of the expense module.
create view ai.expense_entries as
select e.id, e.kind, e.amount, e.currency, e.occurred_on, c.name as category, e.note, e.created_at
from public.expense_entry e
join public.core_category c on c.id = e.category_id;

create view ai.categories as
select id, name, archived from public.core_category;

create view ai.expense_budgets as
select b.id, c.name as category, b.effective_from, b.amount
from public.expense_budget b
left join public.core_category c on c.id = b.category_id;

create view ai.expense_income_targets as
select effective_from, amount from public.expense_income_target;

create view ai.expense_goals as
select id, name, target, deadline, created_at from public.expense_goal;

create view ai.expense_goal_deposits as
select d.id, d.goal_id, g.name as goal, d.amount, d.created_at
from public.expense_goal_deposit d
join public.expense_goal g on g.id = d.goal_id;

grant select on all tables in schema ai to thanghub_ro;
