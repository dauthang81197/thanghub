import type { CalendarEvent } from "./api";
import { dayLabel } from "./labels";
import type { CalendarTask } from "./tasks";

/** One thing on a day: a time an event happens, or a task. */
export type Item = { kind: "event"; key: string; date: string; event: CalendarEvent } | { kind: "task"; key: string; date: string; task: CalendarTask };

export const WEEKDAYS = [
  ["T2", "Thứ Hai"],
  ["T3", "Thứ Ba"],
  ["T4", "Thứ Tư"],
  ["T5", "Thứ Năm"],
  ["T6", "Thứ Sáu"],
  ["T7", "Thứ Bảy"],
  ["CN", "Chủ Nhật"],
] as const;

// Dates are already Vietnam days; UTC arithmetic keeps the machine's own zone out of them.
const at = (date: string) => new Date(`${date}T00:00:00Z`);
const iso = (d: Date) => d.toISOString().slice(0, 10);
export const addDays = (date: string, n: number) => {
  const d = at(date);
  d.setUTCDate(d.getUTCDate() + n);
  return iso(d);
};

export const monthOf = (date: string) => date.slice(0, 7);
export const addMonths = (month: string, n: number) => {
  const d = at(`${month}-01`);
  d.setUTCMonth(d.getUTCMonth() + n);
  return monthOf(iso(d));
};
export const monthLabel = (month: string) => `Tháng ${Number(month.slice(5))}/${month.slice(0, 4)}`;

const mondayIndex = (date: string) => (at(date).getUTCDay() + 6) % 7;
/** T2 … CN. */
export const weekdayOf = (date: string) => WEEKDAYS[mondayIndex(date)][0];
/** The seven days, Monday first, of the week holding `date`. */
export const weekOf = (date: string) => {
  const monday = addDays(date, -mondayIndex(date));
  return [0, 1, 2, 3, 4, 5, 6].map((i) => addDays(monday, i));
};

/** The weeks, Monday first, that hold the whole month, with the neighbouring days that fill them. */
export function weeksOf(month: string) {
  const first = `${month}-01`;
  const last = addDays(`${addMonths(month, 1)}-01`, -1);
  const weeks: string[][] = [];
  for (let day = weekOf(first)[0]; day <= last; day = addDays(day, 7)) {
    weeks.push(weekOf(day));
  }
  return weeks;
}

const timeOf = (item: Item) => (item.kind === "event" ? item.event.time : (item.task.time ?? ""));
/** The hour row an item stands in; null when it has no time. */
export const hourOf = (item: Item) => (timeOf(item) ? Number(timeOf(item).slice(0, 2)) : null);
export const titleOf = (item: Item) => (item.kind === "event" ? item.event.title : item.task.title || "(Chưa đặt tên)");

/** What an item is called aloud, kind first, so it does not rest on its looks. */
export const spokenOf = (item: Item) =>
  item.kind === "event"
    ? `Sự kiện ${item.event.time} ${titleOf(item)}`
    : `Task ${item.task.time ? `${item.task.time} ` : ""}${titleOf(item)}${item.task.done ? ", đã xong" : ""}`;

export const spokenDay = (date: string, count: number) => `${dayLabel(date)}${count ? `, ${count} việc` : ""}`;

const isDone = (item: Item) => Number(item.kind === "task" && item.task.done);

/** Events and dated tasks by day; on each day those without a time come first, then by time, finished tasks last. */
export function byDay(events: CalendarEvent[], tasks: CalendarTask[]) {
  const items: Item[] = [
    ...events.map((event): Item => ({ kind: "event", key: `e ${event.id} ${event.date}`, date: event.date, event })),
    ...tasks.flatMap((task): Item[] => (task.date ? [{ kind: "task", key: `t ${task.id}`, date: task.date, task }] : [])),
  ];
  items.sort((a, b) => isDone(a) - isDone(b) || timeOf(a).localeCompare(timeOf(b)) || titleOf(a).localeCompare(titleOf(b), "vi"));
  const days = new Map<string, Item[]>();
  for (const item of items) {
    const list = days.get(item.date);
    if (list) list.push(item);
    else days.set(item.date, [item]);
  }
  return days;
}

/** The tasks that ask for attention today: due today and not done, and due before today and not done. */
export function pressing(tasks: CalendarTask[], today: string) {
  const open = tasks.filter((t) => t.due && !t.done && t.date);
  return {
    today: open.filter((t) => t.date === today),
    overdue: open.filter((t) => t.date! < today).sort((a, b) => a.date!.localeCompare(b.date!)),
  };
}
