import { useCallback, useEffect, useRef, useState } from "react";
import { type Reminder, actOnReminder, listReminders } from "./calendarApi";
import { FieldError } from "./expenseApi";

/** With the server scanning every 15 s, asking every 20 s shows a reminder well within a minute. */
export const POLL_MS = 20_000;

const when = (iso: string) =>
  new Intl.DateTimeFormat("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
    day: "2-digit",
    month: "2-digit",
    timeZone: "Asia/Ho_Chi_Minh",
  }).format(new Date(iso));

export default function ReminderBell() {
  const [items, setItems] = useState<Reminder[]>([]);
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const root = useRef<HTMLDivElement>(null);
  // Only the newest answer counts, so a slow poll cannot bring back a reminder just dealt with.
  const latest = useRef(0);

  const reload = useCallback(async () => {
    const mine = ++latest.current;
    try {
      const next = await listReminders();
      if (mine !== latest.current) return;
      setItems(next);
      setLoadFailed(false);
    } catch {
      // keep what is on screen and say it may be old; the next poll tries again
      if (mine === latest.current) setLoadFailed(true);
    }
  }, []);

  useEffect(() => {
    void reload();
    const timer = setInterval(() => void reload(), POLL_MS);
    // A background tab throttles timers, so ask again as soon as it is looked at.
    const onVisible = () => document.visibilityState === "visible" && void reload();
    document.addEventListener("visibilitychange", onVisible);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisible);
    };
  }, [reload]);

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

  async function act(id: string, action: "seen" | "snooze") {
    setError(null);
    try {
      await actOnReminder(id, action);
      setItems((list) => list.filter((r) => r.id !== id));
    } catch (e) {
      // 404: it is already gone (handled elsewhere), the reload below shows that.
      if (!(e instanceof FieldError && e.status === 404)) setError("Không lưu được, hãy thử lại.");
    }
    await reload();
  }

  return (
    <div className="bell" ref={root}>
      <span className="sr" aria-live="polite">
        {items.length > 0 ? `Có ${items.length} nhắc đang chờ` : ""}
      </span>
      <button
        type="button"
        className="btn"
        aria-expanded={open}
        onClick={() => {
          setError(null);
          setOpen((v) => !v);
        }}
      >
        <span aria-hidden="true">🔔</span> Nhắc việc
        {items.length > 0 && (
          <>
            <span className="dot" aria-hidden="true" />
            <span className="count">{items.length}</span>
            <span className="sr"> nhắc chưa xem</span>
          </>
        )}
      </button>
      {open && (
        <div className="card bell-panel" role="region" aria-label="Danh sách nhắc">
          {error && (
            <p role="alert" className="err">
              {error}
            </p>
          )}
          {loadFailed && <p className="err">Không tải được nhắc, đang thử lại.</p>}
          {items.length === 0 ? (
            !loadFailed && <p className="muted">Không có nhắc nào.</p>
          ) : (
            <ul>
              {items.map((r) => (
                <li key={r.id}>
                  <strong>{r.title}</strong>
                  <span className="muted">Sự kiện lúc {when(r.eventAt)}</span>
                  <span className="bell-actions">
                    <button type="button" className="btn" aria-label={`Đã xem ${r.title}`} onClick={() => void act(r.id, "seen")}>
                      Đã xem
                    </button>
                    <button type="button" className="btn ghost" aria-label={`Hoãn 10 phút ${r.title}`} onClick={() => void act(r.id, "snooze")}>
                      Hoãn 10 phút
                    </button>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
