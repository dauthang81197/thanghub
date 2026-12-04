import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Card } from "../../../../shared/ui";
import type { Budgets, Category, Entry, Summary } from "../../api";
import { BudgetAlerts } from "../budget/BudgetAlerts";
import { BudgetCard } from "../budget/BudgetCard";
import { IncomeGoalCard } from "../budget/IncomeGoalCard";
import { CategoryTotals } from "./CategoryTotals";
import { EntryList } from "./EntryList";
import { MonthBar } from "./MonthBar";
import { StatCards } from "./StatCards";

export function Dashboard({
  summary,
  budgets,
  categories,
  entries,
  faded,
  onMonth,
  onAdd,
  onEdit,
  onChanged,
  onGone,
}: {
  summary: Summary;
  budgets: Budgets | null;
  categories: Category[];
  entries: Entry[];
  faded: boolean;
  onMonth: (delta: number) => void;
  onAdd: () => void;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const { covered } = usePrivacy();
  return (
    <div className={faded ? "dashboard faded" : "dashboard"}>
      <MonthBar month={summary.month} onMonth={onMonth} />
      {budgets && <BudgetAlerts budgets={budgets} onChanged={onChanged} onAdd={onAdd} />}
      <StatCards summary={summary} />
      {budgets && <BudgetCard budgets={budgets} categories={categories} onChanged={onChanged} />}
      {budgets && <IncomeGoalCard budgets={budgets} onChanged={onChanged} />}
      {(summary.expenseByCategory.length > 0 || summary.incomeByCategory.length > 0) && (
        <div className="cols">
          <CategoryTotals title="Chi theo danh mục" kind="expense" items={summary.expenseByCategory} />
          {covered && summary.incomeByCategory.length > 0 ? (
            <Card>
              <h3>Thu theo danh mục</h3>
              <p className="money">{MASK}</p>
            </Card>
          ) : (
            <CategoryTotals title="Thu theo danh mục" kind="income" items={summary.incomeByCategory} />
          )}
        </div>
      )}
      <EntryList entries={entries} onAdd={onAdd} onEdit={onEdit} onChanged={onChanged} onGone={onGone} />
    </div>
  );
}
