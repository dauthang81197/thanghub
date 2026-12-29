import { type ReactNode, useState } from "react";
import { errorMessage } from "../api";
import { useConfirm } from "../hooks/useConfirm";
import { Button } from "./Button";
import { Card } from "./Card";
import { ConfirmActions } from "./ConfirmActions";
import "./row.css";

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
      <Card className="row-card">
        {children}
        <div className="row-acts">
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
