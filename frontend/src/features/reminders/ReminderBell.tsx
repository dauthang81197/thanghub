import { useEffect, useRef, useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { BellIcon, Button, Card, FormError } from "../../shared/ui";
import { ReminderList } from "./ReminderList";
import { useReminders } from "./useReminders";
import "./reminders.css";

export function ReminderBell({ dataVersion = 0 }: { /** Goes up when reminders may have changed elsewhere. */ dataVersion?: number }) {
  const { items, error, loadFailed, act, clearError, reload } = useReminders();
  useOnBump(dataVersion, () => void reload());
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    const onPointer = (e: Event) => !root.current?.contains(e.target as Node) && setOpen(false);
    document.addEventListener("keydown", onKey);
    document.addEventListener("pointerdown", onPointer);
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("pointerdown", onPointer);
    };
  }, [open]);

  return (
    <div className="bell" ref={root}>
      <span className="sr" aria-live="polite">
        {items.length > 0 ? `Có ${items.length} nhắc đang chờ` : ""}
      </span>
      <Button
        aria-expanded={open}
        onClick={() => {
          clearError();
          setOpen((v) => !v);
        }}
      >
        <BellIcon fontSize="small" aria-hidden="true" />&nbsp;Nhắc việc
        {items.length > 0 && (
          <>
            <span className="dot" aria-hidden="true" />
            <span className="count">{items.length}</span>
            <span className="sr"> nhắc chưa xem</span>
          </>
        )}
      </Button>
      {open && (
        <Card className="bell-panel" role="region" aria-label="Danh sách nhắc">
          <FormError message={error ?? undefined} />
          {loadFailed && <p className="err">Không tải được nhắc, đang thử lại.</p>}
          {items.length === 0 ? (
            !loadFailed && <p className="muted">Không có nhắc nào.</p>
          ) : (
            <ReminderList items={items} onAct={act} />
          )}
        </Card>
      )}
    </div>
  );
}
