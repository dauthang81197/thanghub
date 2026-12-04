import { useState } from "react";
import { errorMessage, isGone } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Button, ConfirmActions, FormError } from "../../../shared/ui";
import { type CalendarEvent, deleteEvent } from "../api";
import { leadLabel, repeatLabel } from "../labels";

export function EventRow({
  event: e,
  onEdit,
  onDeleted,
  onGone,
}: {
  event: CalendarEvent;
  onEdit: () => void;
  onDeleted: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const confirm = useConfirm();
  const [error, setError] = useState<string>();
  const [sending, setSending] = useState(false);

  function cancel() {
    setError(undefined);
    confirm.cancel();
  }

  async function remove() {
    if (sending) return;
    setSending(true);
    setError(undefined);
    try {
      await deleteEvent(e.id);
      await onDeleted();
    } catch (err) {
      if (isGone(err)) await onGone();
      else setError(errorMessage(err, "Không xóa được, hãy thử lại."));
      setSending(false);
    }
  }

  return (
    <li>
      <span className="event-time">{e.time}</span>
      <span className="event-what">
        <strong>{e.title}</strong>
        {e.note && <span className="muted">{e.note}</span>}
      </span>
      <span className="muted event-lead">
        {e.repeat !== "none" && `${repeatLabel(e.repeat)} · `}Nhắc: {leadLabel(e.lead).toLowerCase()}
      </span>
      <span
        className="event-acts"
        onKeyDown={(k) => {
          if (k.key !== "Escape" || !confirm.asking) return;
          k.stopPropagation(); // the question is closed, not the dialog it stands in
          cancel();
        }}
      >
        <ConfirmActions
          confirm={confirm}
          question={`${e.repeat === "none" ? "Xóa sự kiện này?" : "Xóa cả chuỗi lặp này?"} Không khôi phục được.`}
          deleteAriaLabel={`Xóa ${e.title}`}
          confirmAriaLabel={`Xác nhận xóa ${e.title}`}
          busy={sending}
          onCancel={() => setError(undefined)}
          onConfirm={() => void remove()}
        >
          <Button variant="ghost" aria-label={`Sửa ${e.title}`} onClick={onEdit}>
            Sửa
          </Button>
        </ConfirmActions>
      </span>
      <FormError message={error} className="event-err" />
    </li>
  );
}
