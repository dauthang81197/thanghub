import type { CalendarEvent } from "../api";
import { dayLabel } from "../labels";

/** What was true when it was saved: too late to be reminded of. */
export type Saved = { event: CalendarEvent; noReminder: boolean };

/** Says why a saved event is not in the grid being looked at, or that nothing will remind of it. */
export function SavedNotice({ saved, unlisted }: { saved: Saved; unlisted: boolean }) {
  if (!unlisted && !saved.noReminder) return null;
  return (
    <p role="status" className="muted">
      Đã lưu "{saved.event.title}" ({dayLabel(saved.event.date)}, {saved.event.time}).
      {unlisted && " Không có lần nào trong những ngày đang xem."}
      {saved.noReminder && " Giờ nhắc đã qua nên sẽ không có nhắc."}
    </p>
  );
}
