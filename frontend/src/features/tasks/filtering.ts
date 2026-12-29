import type { Column, Option, Task, Value, When } from "./api";

/** What an option list may be filtered by when the cell can also be empty. */
export const NONE = "none";

export type CustomCriterion = {
  /** Text and link columns: part of the text. */
  text: string;
  /** Choice columns: any of these values. */
  choices: string[];
  /** Checkbox columns. */
  checked: "" | "yes" | "no";
  /** Number and date columns: inclusive bounds; numbers are written with a comma or a dot. */
  from: string;
  to: string;
};

/** Every criterion of the advanced filter; an empty one does not narrow anything. Tags are filtered apart. */
export type Criteria = {
  title: string;
  description: string;
  status: string[];
  priority: string[];
  effort: string[];
  type: string[];
  project?: string[];
  goal?: string[];
  account?: string[];
  fbPage?: string[];
  startFrom: string;
  startTo: string;
  dueFrom: string;
  dueTo: string;
  /** Only tasks whose status is not marked done. */
  open: boolean;
  /** Only tasks past their due date and not done. */
  overdue: boolean;
  custom: Record<string, CustomCriterion>;
};

export const EMPTY_CUSTOM: CustomCriterion = { text: "", choices: [], checked: "", from: "", to: "" };

export const EMPTY: Criteria = {
  title: "", description: "", status: [], priority: [], effort: [], type: [],
  startFrom: "", startTo: "", dueFrom: "", dueTo: "", open: false, overdue: false, custom: {},
};

/** Today and now in Vietnam as `YYYY-MM-DD HH:mm`, which compares as text. */
export function nowInVietnam(at = new Date()) {
  const zone = { timeZone: "Asia/Ho_Chi_Minh" };
  return `${at.toLocaleDateString("sv-SE", zone)} ${at.toLocaleTimeString("sv-SE", { ...zone, hour: "2-digit", minute: "2-digit" })}`;
}

export const isDone = (task: Task, options: Option[]) => options.find((o) => o.id === task.status)?.done === true;

/** A due day without a time lasts until the end of that day. */
export function isOverdue(task: Task, options: Option[], now: string) {
  if (!task.due || isDone(task, options)) return false;
  return `${task.due.date} ${task.due.time ?? "23:59"}` < now;
}

/**
 * What there is to do today: unfinished tasks that are due by today or have started, and those due today that are
 * already done, so the day's progress shows.
 */
export function isForToday(task: Task, options: Option[], now: string) {
  const today = now.slice(0, 10);
  if (task.due?.date === today) return true;
  if (isDone(task, options)) return false;
  return (!!task.due && task.due.date < today) || (!!task.start && task.start.date <= today);
}

const hasText = (value: string | null | undefined, part: string) =>
  !part.trim() || (value ?? "").toLocaleLowerCase("vi").includes(part.trim().toLocaleLowerCase("vi"));
const inChoices = (chosen: string[], id: string | null) => chosen.length === 0 || chosen.some((c) => (c === NONE ? !id : c === id));
const inDays = (when: When | null, from: string, to: string) =>
  (!from && !to) || (!!when && (!from || when.date >= from) && (!to || when.date <= to));
const toNumber = (text: string) => (text.trim() === "" ? NaN : Number(text.trim().replace(",", ".")));

function matchesCustom(column: Column, value: Value | undefined, c: CustomCriterion) {
  switch (column.kind) {
    case "text":
    case "link":
      return hasText(typeof value === "string" ? value : "", c.text);
    case "select":
    case "multi": {
      if (c.choices.length === 0) return true;
      const held = typeof value === "string" ? [value] : Array.isArray(value) ? value : [];
      return c.choices.some((id) => (id === NONE ? held.length === 0 : held.includes(id)));
    }
    case "checkbox":
      return c.checked === "" || (c.checked === "yes") === (value === true);
    case "number": {
      const [from, to, n] = [toNumber(c.from), toNumber(c.to), toNumber(typeof value === "string" ? value : "")];
      if (Number.isNaN(from) && Number.isNaN(to)) return true;
      return !Number.isNaN(n) && (Number.isNaN(from) || n >= from) && (Number.isNaN(to) || n <= to);
    }
    case "date":
      return inDays((value as When | undefined) ?? null, c.from, c.to);
  }
}

/** How many criteria narrow the list; tags count as one when any is picked. */
export function activeCount(c: Criteria, tags: string[]) {
  const custom = Object.values(c.custom).filter((x) => x.text.trim() || x.choices.length || x.checked || x.from || x.to).length;
  const plain = [c.title.trim(), c.description.trim(), c.status.length, c.priority.length, c.effort.length, c.type.length, c.project?.length, c.goal?.length, c.account?.length, c.fbPage?.length, c.startFrom || c.startTo, c.dueFrom || c.dueTo, c.open, c.overdue, tags.length];
  return plain.filter(Boolean).length + custom;
}

export function matches(task: Task, c: Criteria, columns: Column[], options: Option[], now: string) {
  if (c.open && isDone(task, options)) return false;
  if (c.overdue && !isOverdue(task, options, now)) return false;
  return (
    hasText(task.title, c.title) &&
    hasText(task.description, c.description) &&
    inChoices(c.status, task.status) &&
    inChoices(c.priority, task.priority) &&
    inChoices(c.effort, task.effort) &&
    inChoices(c.type, task.type) &&
    inChoices(c.project ?? [], task.project ?? null) &&
    inChoices(c.goal ?? [], task.goal ?? null) &&
    inChoices(c.account ?? [], task.account ?? null) &&
    inChoices(c.fbPage ?? [], task.fbPage ?? null) &&
    inDays(task.start, c.startFrom, c.startTo) &&
    inDays(task.due, c.dueFrom, c.dueTo) &&
    columns.every((col) => !c.custom[col.id] || matchesCustom(col, task.values?.[col.id], c.custom[col.id]))
  );
}

export type Sort = { key: string; dir: "asc" | "desc" };

/** The order when no column is chosen: overdue first, then not done, then done; the nearest due day first. */
export function defaultOrder(tasks: Task[], options: Option[], now: string) {
  const group = (t: Task) => (isOverdue(t, options, now) ? 0 : isDone(t, options) ? 2 : 1);
  const due = (t: Task) => (t.due ? `${t.due.date} ${t.due.time ?? "23:59"}` : "￿");
  return [...tasks].sort((a, b) => group(a) - group(b) || due(a).localeCompare(due(b)) || a.createdAt.localeCompare(b.createdAt));
}

function sortValue(task: Task, key: string, options: Option[], columns: Column[]): string | number | null {
  const named = (id: string | null) => options.find((o) => o.id === id)?.name ?? null;
  const placed = (id: string | null) => options.find((o) => o.id === id)?.position ?? null;
  const day = (w: When | null) => (w ? `${w.date} ${w.time ?? "00:00"}` : null);
  switch (key) {
    case "title": return task.title || null;
    case "description": return task.description || null;
    case "status": return placed(task.status);
    case "priority": return placed(task.priority);
    case "effort": return placed(task.effort);
    case "type": return named(task.type);
    case "project": return named(task.project ?? null);
    case "goal": return named(task.goal ?? null);
    case "account": return named(task.account ?? null);
    case "fbPage": return named(task.fbPage ?? null);
    case "tags": return task.tags.map(named).filter(Boolean).sort().join(", ") || null;
    case "start": return day(task.start);
    case "due": return day(task.due);
  }
  const column = columns.find((c) => c.id === key);
  const value = task.values?.[key];
  if (!column || value === undefined) return null;
  switch (column.kind) {
    case "number": return Number.isNaN(toNumber(String(value))) ? null : toNumber(String(value));
    case "checkbox": return value === true ? 1 : 0;
    case "date": return day(value as When);
    case "select": return named(String(value));
    case "multi": return (value as string[]).map(named).filter(Boolean).sort().join(", ") || null;
    default: return String(value) || null;
  }
}

/** Sorts by one column; empty cells stay last whichever way it goes, and ties keep their order. */
export function sortBy(tasks: Task[], sort: Sort, options: Option[], columns: Column[]) {
  const sign = sort.dir === "asc" ? 1 : -1;
  const keyed = tasks.map((t) => ({ t, v: sortValue(t, sort.key, options, columns) }));
  return keyed
    .sort((a, b) => {
      if (a.v === null || b.v === null) return a.v === b.v ? 0 : a.v === null ? 1 : -1;
      const order = typeof a.v === "number" && typeof b.v === "number" ? a.v - b.v : String(a.v).localeCompare(String(b.v), "vi");
      return sign * order;
    })
    .map((x) => x.t);
}

export const PAGE_SIZES = [10, 20, 50, 100];
export const DEFAULT_PAGE_SIZE = 20;
