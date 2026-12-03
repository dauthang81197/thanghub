import type { CalendarEvent } from "../api";
import { dayLabel } from "../labels";

/** What was true when it was saved: already over, or too late to be reminded of. */
export type Saved = { event: CalendarEvent; past: boolean; noReminder: boolean };

/** Says why a saved event is not listed, or that nothing will remind of it. */
export function SavedNotice({ saved, unlisted }: { saved: Saved; unlisted: boolean }) {
  if (!unlisted && !saved.noReminder) return null;
  return (
    <p role="status" className="muted">
      Đã lưu "{saved.event.title}" ({dayLabel(saved.event.date)}, {saved.event.time}).
      {unlisted && (saved.past ? " Sự kiện đã qua nên không hiện ở đây." : " Sự kiện nằm ngoài 30 ngày tới nên chưa hiện ở đây.")}
      {saved.noReminder && " Giờ nhắc đã qua nên sẽ không có nhắc."}
    </p>
  );
}
