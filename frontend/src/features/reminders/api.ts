import { requestJson, requestVoid } from "../../shared/api";

export type Reminder = { id: string; title: string; eventAt: string; dueAt: string };

const url = "/api/v1/reminders";

export const listReminders = () => requestJson<Reminder[]>(url);
export const actOnReminder = (id: string, action: "seen" | "snooze") => requestVoid(`${url}/${id}/${action}`, { method: "POST" });
