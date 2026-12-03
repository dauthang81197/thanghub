import { useConfirm } from "../../../../shared/hooks/useConfirm";
import { money } from "../../../../shared/lib/format";
import { Button, ConfirmActions } from "../../../../shared/ui";
import type { Deposit } from "../../api";

export function DepositRow({ deposit: d, onEdit, onDelete }: { deposit: Deposit; onEdit: () => void; onDelete: () => Promise<void> }) {
  const confirm = useConfirm();
  return (
    <li>
      <span>
        {money(d.amount)} <span className="hint">{new Date(d.createdAt).toLocaleDateString("vi-VN")}</span>
      </span>
      <span className="actions">
        <ConfirmActions
          confirm={confirm}
          question="Xóa khoản này? Không khôi phục được."
          deleteAriaLabel={`Xóa khoản ${money(d.amount)}`}
          confirmLabel="Xóa hẳn"
          confirmAriaLabel={`Xác nhận xóa khoản ${money(d.amount)}`}
          cancelLabel="Hủy"
          onConfirm={() => void onDelete()}
        >
          <Button variant="ghost" aria-label={`Sửa khoản ${money(d.amount)}`} onClick={onEdit}>
            Sửa
          </Button>
        </ConfirmActions>
      </span>
    </li>
  );
}
