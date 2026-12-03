import { Button } from "../../shared/ui";
import type { Reminder } from "./api";

const when = (iso: string) =>
  new Intl.DateTimeFormat("vi-VN", { hour: "2-digit", minute: "2-digit", day: "2-digit", month: "2-digit", timeZone: "Asia/Ho_Chi_Minh" }).format(
    new Date(iso),
  );

export function ReminderList({ items, onAct }: { items: Reminder[]; onAct: (id: string, action: "seen" | "snooze") => Promise<void> }) {
  return (
    <ul>
      {items.map((r) => (
        <li key={r.id}>
          <strong>{r.title}</strong>
          <span className="muted">Sự kiện lúc {when(r.eventAt)}</span>
          <span className="bell-actions">
            <Button aria-label={`Đã xem ${r.title}`} onClick={() => void onAct(r.id, "seen")}>
              Đã xem
            </Button>
            <Button variant="ghost" aria-label={`Hoãn 10 phút ${r.title}`} onClick={() => void onAct(r.id, "snooze")}>
              Hoãn 10 phút
            </Button>
          </span>
        </li>
      ))}
    </ul>
  );
}
