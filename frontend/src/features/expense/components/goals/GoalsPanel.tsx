import { useState } from "react";
import { isGone } from "../../../../shared/api";
import { useResource } from "../../../../shared/hooks/useResource";
import { plainAmount } from "../../../../shared/lib/format";
import { AmountDialog, Button, Dialog, EmptyState, ErrorBanner, Skeleton } from "../../../../shared/ui";
import { addDeposit, createGoal, deleteDeposit, deleteGoal, type Deposit, type Goal, listGoals, updateDeposit, updateGoal } from "../../api";
import { GoalCard } from "./GoalCard";
import { GoalForm } from "./GoalForm";
import "../../expense.css";

type DialogState = { kind: "goal"; goal?: Goal } | { kind: "deposit"; goal: Goal; deposit?: Deposit } | null;

const GONE = "Mục tiêu hoặc khoản này không còn nữa; danh sách đã được nạp lại.";

/** The "Mục tiêu" tab: savings goals with the amounts the owner sets aside. */
export function GoalsPanel() {
  const { data: goals, loadError, reload } = useResource(listGoals);
  const [notice, setNotice] = useState<string | null>(null);
  const [dialog, setDialog] = useState<DialogState>(null);

  /** Runs a delete; the list is reloaded either way, and a failure or an already gone item is said. */
  async function remove(change: () => Promise<unknown>) {
    try {
      await change();
      setNotice(null);
    } catch (err) {
      setNotice(isGone(err) ? GONE : "Không xóa được, hãy thử lại.");
    } finally {
      await reload();
    }
  }

  const create = () => setDialog({ kind: "goal" });

  return (
    <div className="goals">
      <div className="head-row">
        <h2>Mục tiêu tiết kiệm</h2>
        <Button variant="primary" onClick={create}>
          Tạo mục tiêu
        </Button>
      </div>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được mục tiêu, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}
      {goals === null ? (
        !loadError && <Skeleton />
      ) : goals.length === 0 ? (
        <EmptyState message="Chưa có mục tiêu nào." action={{ label: "Tạo mục tiêu đầu tiên", onClick: create }} />
      ) : (
        <ul className="goal-list" aria-label="Các mục tiêu">
          {goals.map((g) => (
            <GoalCard
              key={g.id}
              goal={g}
              onEdit={() => setDialog({ kind: "goal", goal: g })}
              onAdd={() => setDialog({ kind: "deposit", goal: g })}
              onEditDeposit={(deposit) => setDialog({ kind: "deposit", goal: g, deposit })}
              onDeleteDeposit={(id) => remove(() => deleteDeposit(g.id, id))}
              onDelete={() => remove(() => deleteGoal(g.id))}
            />
          ))}
        </ul>
      )}

      {dialog?.kind === "goal" && (
        <Dialog title={dialog.goal ? "Sửa mục tiêu" : "Tạo mục tiêu"} onClose={() => setDialog(null)}>
          <GoalForm
            initial={dialog.goal}
            onCancel={() => setDialog(null)}
            onSubmit={async (draft) => {
              const goal = dialog.goal;
              await (goal ? updateGoal(goal.id, draft) : createGoal(draft));
              setDialog(null);
              setNotice(null);
              await reload();
            }}
            onGone={async () => {
              setDialog(null);
              setNotice("Mục tiêu này không còn nữa; danh sách đã được nạp lại.");
              await reload();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "deposit" && (
        <AmountDialog
          title={dialog.deposit ? "Sửa khoản đã dành" : "Thêm tiền đã dành"}
          label="Số tiền"
          initial={dialog.deposit ? plainAmount(dialog.deposit.amount) : ""}
          submitLabel={dialog.deposit ? "Lưu" : "Thêm"}
          onClose={() => setDialog(null)}
          onSubmit={async (amount) => {
            const { goal, deposit } = dialog;
            try {
              await (deposit ? updateDeposit(goal.id, deposit.id, amount) : addDeposit(goal.id, amount));
              setNotice(null);
            } catch (err) {
              if (!isGone(err)) throw err;
              setNotice(GONE);
            }
            await reload();
          }}
        />
      )}
    </div>
  );
}
