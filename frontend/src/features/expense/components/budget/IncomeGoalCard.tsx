import { useEffect, useState } from "react";
import { money, plainAmount } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { AmountDialog, Button, Card, ProgressBar } from "../../../../shared/ui";
import { type Budgets, clearIncomeGoal, setIncomeGoal } from "../../api";

/** Wanted income for the month and how much has come in. Income is green, never mixed up with spending. */
export function IncomeGoalCard({ budgets, onChanged }: { budgets: Budgets; onChanged: () => Promise<void> }) {
  const [open, setOpen] = useState(false);
  const goal = budgets.income ?? null;
  const { covered, reveal } = usePrivacy();
  // A dialog left open when the figures were covered does not come back by itself.
  useEffect(() => {
    if (covered) setOpen(false);
  }, [covered]);
  if (covered) {
    return (
      <Card className="income-goal">
        <div className="row">
          <h3>Mục tiêu thu nhập</h3>
          <Button onClick={() => void reveal()}>Nhập mã để xem</Button>
        </div>
        <p className="money">{MASK}</p>
      </Card>
    );
  }
  return (
    <Card className="income-goal">
      <div className="row">
        <h3>Mục tiêu thu nhập</h3>
        <Button onClick={() => setOpen(true)}>{goal ? "Sửa mục tiêu thu" : "Đặt mục tiêu thu"}</Button>
      </div>
      {goal ? (
        <>
          <p className="money">
            Thu <span className="income">{money(goal.earned)}</span> / {money(goal.amount)} ({goal.percent}%)
            {Number(goal.remaining) > 0 ? ` · còn thiếu ${money(goal.remaining)}` : " · Đạt mục tiêu"}
          </p>
          <ProgressBar percent={goal.percent} tone="income" />
        </>
      ) : (
        <p className="muted">Chưa đặt mục tiêu thu. Đặt mức thu mong muốn cho tháng để xem tiến độ.</p>
      )}
      {open && (
        <AmountDialog
          title="Mục tiêu thu nhập"
          label="Mức thu mong muốn"
          initial={goal ? plainAmount(goal.amount) : ""}
          hint="Áp dụng từ tháng này trở đi. Để trống là bỏ mục tiêu."
          submitLabel="Lưu"
          onClose={() => setOpen(false)}
          onSubmit={async (amount) => {
            if (amount === "") await clearIncomeGoal(budgets.month);
            else await setIncomeGoal(budgets.month, amount);
            await onChanged();
          }}
        />
      )}
    </Card>
  );
}
