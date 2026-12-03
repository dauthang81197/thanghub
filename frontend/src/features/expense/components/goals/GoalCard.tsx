import { useConfirm } from "../../../../shared/hooks/useConfirm";
import { money, showDate } from "../../../../shared/lib/format";
import { Badge, Button, Card, ConfirmActions, ProgressBar } from "../../../../shared/ui";
import type { Deposit, Goal } from "../../api";
import { DepositRow } from "./DepositRow";

export function GoalCard({
  goal,
  onEdit,
  onAdd,
  onEditDeposit,
  onDeleteDeposit,
  onDelete,
}: {
  goal: Goal;
  onEdit: () => void;
  onAdd: () => void;
  onEditDeposit: (deposit: Deposit) => void;
  onDeleteDeposit: (id: string) => Promise<void>;
  onDelete: () => Promise<void>;
}) {
  const confirm = useConfirm();
  return (
    <Card component="li" className="goal">
      <div className="row">
        <h3>
          {goal.name}
          {goal.completed && <Badge tone="income" label="Hoàn thành" />}
        </h3>
        <span className="hint">{goal.deadline ? `Hạn ${showDate(goal.deadline)}` : "Không có hạn"}</span>
      </div>
      <p className="money">
        {money(goal.saved)} / {money(goal.target)} · {goal.percent}%{!goal.completed && <> · còn thiếu {money(goal.remaining)}</>}
      </p>
      <ProgressBar percent={goal.percent} tone="income" />
      {goal.deposits.length > 0 && (
        <ul className="deposits" aria-label={`Các khoản đã dành cho ${goal.name}`}>
          {goal.deposits.map((d) => (
            <DepositRow key={d.id} deposit={d} onEdit={() => onEditDeposit(d)} onDelete={() => onDeleteDeposit(d.id)} />
          ))}
        </ul>
      )}
      <div className="goal-actions">
        <ConfirmActions
          confirm={confirm}
          question="Xóa mục tiêu và mọi khoản đã dành? Không khôi phục được."
          deleteLabel="Xóa mục tiêu"
          confirmLabel="Xóa hẳn"
          cancelLabel="Hủy"
          onConfirm={() => void onDelete()}
        >
          <Button onClick={onAdd}>Thêm tiền đã dành</Button>
          <Button variant="ghost" onClick={onEdit}>
            Sửa mục tiêu
          </Button>
        </ConfirmActions>
      </div>
    </Card>
  );
}
