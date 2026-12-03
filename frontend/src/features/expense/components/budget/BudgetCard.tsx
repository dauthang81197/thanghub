import { useState } from "react";
import { money } from "../../../../shared/lib/format";
import { Button, Card, Dialog } from "../../../../shared/ui";
import type { Budgets, Category } from "../../api";
import { monthLabel } from "../../month";
import { BudgetForm } from "./BudgetForm";
import { BudgetUsageRow } from "./BudgetUsageRow";

/** The month's budgets with how much of each is used, and the dialog to set them. */
export function BudgetCard({ budgets, categories, onChanged }: { budgets: Budgets; categories: Category[]; onChanged: () => Promise<void> }) {
  const [open, setOpen] = useState(false);
  const has = budgets.total !== null || budgets.categories.length > 0;
  const forecast = budgets.forecast ?? null;

  return (
    <Card className="budgets">
      <div className="row">
        <h3>Ngân sách</h3>
        <Button onClick={() => setOpen(true)}>{has ? "Sửa ngân sách" : "Đặt ngân sách"}</Button>
      </div>
      {forecast && (
        <p className="forecast">
          Dự báo chi cuối tháng: <strong className="money">{money(forecast.amount)}</strong>
          {forecast.overBudget && <span className="over"> · Dự báo vượt ngân sách {money(forecast.overBudget)}</span>}
        </p>
      )}
      {has ? (
        <ul aria-label="Mức dùng ngân sách" className="cats">
          {budgets.total && <BudgetUsageRow usage={budgets.total} label="Cả tháng" />}
          {budgets.categories.map((c) => (
            <BudgetUsageRow key={c.categoryId} usage={c} />
          ))}
        </ul>
      ) : (
        <p className="muted">Chưa đặt ngân sách. Đặt một mức để được báo khi sắp chạm hoặc vượt.</p>
      )}
      {open && (
        <Dialog title={`Ngân sách tháng ${monthLabel(budgets.month)}`} onClose={() => setOpen(false)}>
          <BudgetForm
            budgets={budgets}
            categories={categories}
            onCancel={() => setOpen(false)}
            onSaved={async () => {
              setOpen(false);
              await onChanged();
            }}
            onPartial={onChanged}
          />
        </Dialog>
      )}
    </Card>
  );
}
