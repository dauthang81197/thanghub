import type { SchedulerEvent } from "../../shared/ui/EventCalendar";
import { addDays, type Item, titleOf, weekOf, weeksOf } from "./month";
import type { View } from "./view";

export const ZONE = "Asia/Ho_Chi_Minh";
/** Nothing here has a length yet; an hour is what Google Calendar is told too. */
const MINUTES = 60;

const two = (n: number) => String(n).padStart(2, "0");

/** The end of a block that starts at `time`, kept inside its day so it never reads as two days. */
function endOf(time: string) {
  const [h, m] = time.split(":").map(Number);
  const end = Math.min(h * 60 + m + MINUTES, 23 * 60 + 59);
  return `${two(Math.floor(end / 60))}:${two(end % 60)}`;
}

/** A date as the scheduler wants it: noon in Vietnam, so no zone can move it to another day. */
export const asDate = (day: string) => new Date(`${day}T12:00:00+07:00`);

/** The Vietnam day and time of what the scheduler hands back: a Date, an instant or a wall time. */
export function vietnam(value: Date | string) {
  if (typeof value === "string" && !/(Z|[+-]\d\d:\d\d)$/.test(value)) {
    return { date: value.slice(0, 10), time: value.slice(11, 16) };
  }
  const shifted = new Date(new Date(value).getTime() + 7 * 3_600_000).toISOString();
  return { date: shifted.slice(0, 10), time: shifted.slice(11, 16) };
}

export function toScheduler(item: Item): SchedulerEvent {
  const task = item.kind === "task" ? item.task : null;
  const time = item.kind === "event" ? item.event.time : item.task.time;
  const title = titleOf(item);
  const common = {
    id: item.key,
    title: task ? `${task.done ? "☑" : "☐"} ${title}` : title,
    color: task ? (task.done ? ("grey" as const) : ("orange" as const)) : ("indigo" as const),
    className: task?.done ? "cal-done" : `cal-${item.kind}`,
    // A repeating event is changed as a whole, in its form: dragging one time of it would be a guess.
    draggable: item.kind === "event" ? item.event.repeat === "none" : !task!.done,
    resizable: false,
  };
  return time
    ? { ...common, start: `${item.date}T${time}:00`, end: `${item.date}T${endOf(time)}:00`, timezone: ZONE }
    : { ...common, start: item.date, end: addDays(item.date, 1), allDay: true };
}

/** The days the shown view needs; the agenda looks twelve days ahead. */
export function datesOf(view: View) {
  if (view.mode === "month") return weeksOf(view.day.slice(0, 7)).flat();
  if (view.mode === "week") return weekOf(view.day);
  if (view.mode === "agenda") return Array.from({ length: 12 }, (_, i) => addDays(view.day, i));
  return [view.day];
}
