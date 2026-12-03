import { useState } from "react";
import { money } from "../../../../shared/lib/format";
import { Button, FormError } from "../../../../shared/ui";
import { type BudgetAlert, type Budgets, dismissAlert } from "../../api";
import { Notice } from "./Notice";

/** Warnings that a budget is about to be, or has been, used up. Words carry the meaning, colour only helps. */
export function BudgetAlerts({ budgets, onChanged, onAdd }: { budgets: Budgets; onChanged: () => Promise<void>; onAdd: () => void }) {
  const [error, setError] = useState(false);
  const reminder = budgets.reminder ?? null;
  if (budgets.alerts.length === 0 && !error && !reminder) return null;

  async function hide(alert: BudgetAlert) {
    try {
      await dismissAlert(budgets.month, alert.scope, alert.level);
      setError(false);
      await onChanged();
    } catch {
      setError(true);
    }
  }

  return (
    <div className="alerts" role="status" aria-label="Cảnh báo ngân sách">
      {budgets.alerts.map((a) => {
        const what = a.scope === "total" ? "ngân sách cả tháng" : `ngân sách ${a.name}`;
        const over = Number(a.spent) - Number(a.amount);
        const unusual = a.level === "unusual";
        return (
          <Notice
            key={`${a.scope}-${a.level}`}
            level={a.level}
            action={
              <Button variant="ghost" aria-label={unusual ? `Ẩn cảnh báo ${a.name} cao bất thường` : `Ẩn cảnh báo ${what}`} onClick={() => void hide(a)}>
                Ẩn
              </Button>
            }
          >
            {unusual ? (
              <>
                <strong>{a.name} cao bất thường</strong>: {money(a.spent)}, thường khoảng {money(a.amount)}
              </>
            ) : (
              <>
                <strong>{a.level === "over" ? "Vượt" : "Sắp chạm"}</strong> {what}: đã chi {money(a.spent)} / {money(a.amount)} ({a.percent}%)
                {a.level === "over" && over > 0 ? `, vượt ${money(over)}` : ""}
              </>
            )}
          </Notice>
        );
      })}
      <FormError message={error ? "Không ẩn được cảnh báo, hãy thử lại." : undefined} />
      {reminder && (
        <Notice level="remind" action={<Button onClick={onAdd}>Thêm khoản</Button>}>
          Bạn chưa ghi khoản nào trong {reminder.days} ngày.
        </Notice>
      )}
    </div>
  );
}
