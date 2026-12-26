import { type ReactNode, useState } from "react";
import { errorMessage } from "../../shared/api";
import { useConfirm } from "../../shared/hooks/useConfirm";
import { Button, Card, ConfirmActions } from "../../shared/ui";

/** One thing as a card: what it is, then edit and a delete that is asked twice. */
export function Row({
  name,
  question,
  onEdit,
  onDelete,
  onError,
  actions,
  children,
}: {
  name: string;
  question: string;
  onEdit: () => void;
  onDelete: () => Promise<void>;
  onError: (message: string) => void;
  actions?: ReactNode;
  children: ReactNode;
}) {
  const confirm = useConfirm();
  const [busy, setBusy] = useState(false);

  async function remove() {
    setBusy(true);
    try {
      await onDelete();
    } catch (e) {
      onError(errorMessage(e, "Không xóa được, hãy thử lại."));
      confirm.cancel();
    } finally {
      setBusy(false);
    }
  }

  return (
    <li>
      <Card className="prj-card">
        {children}
        <div className="prj-acts">
          <ConfirmActions
            confirm={confirm}
            question={question}
            busy={busy}
            deleteAriaLabel={`Xóa ${name}`}
            confirmAriaLabel={`Xác nhận xóa ${name}`}
            onConfirm={() => void remove()}
          >
            {actions}
            <Button onClick={onEdit} aria-label={`Sửa ${name}`}>
              Sửa
            </Button>
          </ConfirmActions>
        </div>
      </Card>
    </li>
  );
}
