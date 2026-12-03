import { Fragment, type ReactNode } from "react";
import type { Confirm } from "../hooks/useConfirm";
import { Button } from "./Button";

/**
 * A row's actions ending in a delete that is asked twice. Pair it with `useConfirm`.
 * `children` are the other actions, shown while nothing is being asked.
 */
export function ConfirmActions({
  confirm,
  question,
  onConfirm,
  deleteLabel = "Xóa",
  deleteAriaLabel,
  confirmLabel = "Xác nhận xóa",
  confirmAriaLabel,
  cancelLabel = "Hủy xóa",
  busy,
  onCancel,
  children,
}: {
  confirm: Confirm;
  question: string;
  onConfirm: () => void;
  deleteLabel?: string;
  deleteAriaLabel?: string;
  confirmLabel?: string;
  confirmAriaLabel?: string;
  cancelLabel?: string;
  busy?: boolean;
  onCancel?: () => void;
  children?: ReactNode;
}) {
  function cancel() {
    onCancel?.();
    confirm.cancel();
  }
  return confirm.asking ? (
    <Fragment key="ask">
      <span className="confirm-question">{question}</span>
      <Button variant="danger" aria-label={confirmAriaLabel} disabled={busy} onClick={onConfirm}>
        {confirmLabel}
      </Button>
      <Button variant="ghost" autoFocus onClick={cancel}>
        {cancelLabel}
      </Button>
    </Fragment>
  ) : (
    <Fragment key="idle">
      {children}
      <Button variant="ghost" aria-label={deleteAriaLabel} autoFocus={confirm.cancelled} onClick={confirm.ask}>
        {deleteLabel}
      </Button>
    </Fragment>
  );
}
