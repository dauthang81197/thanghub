import { useState } from "react";
import { money } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Button, FormError } from "../../../../shared/ui";
import { type BudgetAlert, type Budgets, dismissAlert } from "../../api";
import { Notice } from "./Notice";

/** The warnings of the savings plan: what happened, what is compared with, and the words for "Ẩn". */
const PLAN_ALERTS = {
  daymax: { title: "Vượt trần ngày", spent: "hôm nay đã chi", limit: "trần", hide: "Ẩn cảnh báo vượt trần ngày" },
  dayusual: { title: "Vượt mức thường ngày", spent: "hôm nay đã chi", limit: "mức thường", hide: "Ẩn cảnh báo vượt mức thường ngày" },
  pace: { title: "Chi nhanh hơn kế hoạch", spent: "cả kỳ lương dự phóng", limit: "tối đa", hide: "Ẩn cảnh báo chi nhanh hơn kế hoạch" },
} as const;

/** Warnings that a budget is about to be, or has been, used up. Words carry the meaning, colour only helps. */
export function BudgetAlerts({ budgets, onChanged, onAdd }: { budgets: Budgets; onChanged: () => Promise<void>; onAdd: () => void }) {
  const [error, setError] = useState(false);
  const reminder = budgets.reminder ?? null;
  const { covered } = usePrivacy();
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
        const ofPlan = a.level === "daymax" || a.level === "dayusual" || a.level === "pace" ? PLAN_ALERTS[a.level] : null;
        return (
          <Notice
            key={`${a.scope}-${a.level}`}
            level={a.level}
            action={
              <Button variant="ghost" aria-label={ofPlan ? ofPlan.hide : unusual ? `Ẩn cảnh báo ${a.name} cao bất thường` : `Ẩn cảnh báo ${what}`} onClick={() => void hide(a)}>
                Ẩn
              </Button>
            }
          >
            {ofPlan ? (
              <>
                {/* The plan's ceilings are worked out from the salary; the usual day is not. */}
                <strong>{ofPlan.title}</strong>: {ofPlan.spent} {money(a.spent)}, {ofPlan.limit}{" "}
                {covered && a.level !== "dayusual" ? MASK : money(a.amount)}
              </>
            ) : unusual ? (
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
