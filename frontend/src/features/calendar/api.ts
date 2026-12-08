import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type Repeat = "none" | "daily" | "weekly" | "monthly";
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
export type EventInput = { title: string; date: string; time: string; note: string; lead: string; repeat: Repeat };

const url = "/api/v1/calendar/events";

/** Every time an event happens on the days `from` to `to` (YYYY-MM-DD), both included. */
export const listEvents = (from: string, to: string) => requestJson<CalendarEvent[]>(`${url}?from=${from}&to=${to}`);
export const createEvent = (event: EventInput) => requestJson<CalendarEvent>(url, jsonInit("POST", event));
export const updateEvent = (id: string, event: EventInput) => requestJson<CalendarEvent>(`${url}/${id}`, jsonInit("PUT", event));
export const deleteEvent = (id: string) => requestVoid(`${url}/${id}`, { method: "DELETE" });

export type GoogleStatus = { configured: boolean; connected: boolean; broken: boolean; waiting: number };

const google = "/api/v1/calendar/google";

export const googleStatus = () => requestJson<GoogleStatus>(google);
export const connectGoogle = () => requestJson<{ url: string }>(`${google}/connect`, { method: "POST" });
export const disconnectGoogle = () => requestVoid(google, { method: "DELETE" });
