import { apiFetch } from "./api";
import { FieldError } from "./expenseApi";

export type CalendarEvent = {
  id: string;
  title: string;
  /** Vietnam local date (YYYY-MM-DD) and time (HH:mm) of this time it happens. */
  date: string;
  time: string;
  startsAt: string;
  note: string | null;
  lead: number;
  repeat: Repeat;
  /** First date of the series; equals {@link date} for a one-off. */
  startDate: string;
};
export type Repeat = "none" | "daily" | "weekly" | "monthly";
export type EventInput = { title: string; date: string; time: string; note: string; lead: string; repeat: Repeat };
export type Reminder = { id: string; title: string; eventAt: string; dueAt: string };

export const LEADS: { value: string; label: string }[] = [
  { value: "0", label: "Đúng giờ" },
  { value: "10", label: "Trước 10 phút" },
  { value: "30", label: "Trước 30 phút" },
  { value: "60", label: "Trước 1 giờ" },
  { value: "1440", label: "Trước 1 ngày" },
];

export const REPEATS: { value: Repeat; label: string }[] = [
  { value: "none", label: "Không lặp" },
  { value: "daily", label: "Hằng ngày" },
  { value: "weekly", label: "Hằng tuần" },
  { value: "monthly", label: "Hằng tháng" },
];

async function fail(res: Response): Promise<never> {
  let body: { detail?: string; field?: string } = {};
  try {
    body = await res.json();
  } catch {
    // not a problem document
  }
  throw new FieldError(body.field, body.detail ?? `Yêu cầu không thành công (${res.status})`, res.status);
}

export async function listUpcoming(): Promise<CalendarEvent[]> {
  const res = await apiFetch("/api/v1/calendar/events");
  return res.ok ? ((await res.json()) as CalendarEvent[]) : fail(res);
}

async function send(path: string, method: string, event: EventInput): Promise<CalendarEvent> {
  const res = await apiFetch(path, {
    method,
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(event),
  });
  return res.ok ? ((await res.json()) as CalendarEvent) : fail(res);
}

export const createEvent = (event: EventInput) => send("/api/v1/calendar/events", "POST", event);

export const updateEvent = (id: string, event: EventInput) => send(`/api/v1/calendar/events/${id}`, "PUT", event);

export async function deleteEvent(id: string): Promise<void> {
  const res = await apiFetch(`/api/v1/calendar/events/${id}`, { method: "DELETE" });
  if (!res.ok) await fail(res);
}

export async function listReminders(): Promise<Reminder[]> {
  const res = await apiFetch("/api/v1/reminders");
  return res.ok ? ((await res.json()) as Reminder[]) : fail(res);
}

export async function actOnReminder(id: string, action: "seen" | "snooze"): Promise<void> {
  const res = await apiFetch(`/api/v1/reminders/${id}/${action}`, { method: "POST" });
  if (!res.ok) await fail(res);
}
