import type { Column, Kind, Option, Property, When } from "./api";
import { LINK_NAMES, type LinkKey } from "./links";

/** One column of the table. `property` is set when it has a list of values; `custom` when the owner added it. */
export type ColumnInfo = { key: string; name: string; property?: Property; custom?: Column };

const BUILT_IN: ColumnInfo[] = [
  { key: "title", name: "Task name" },
  { key: "status", name: "Status", property: "status" },
  { key: "tags", name: "Tags", property: "tags" },
  { key: "start", name: "Start date" },
  { key: "due", name: "Due date" },
  { key: "priority", name: "Priority", property: "priority" },
  { key: "type", name: "Task type", property: "type" },
  { key: "description", name: "Description" },
  { key: "effort", name: "Effort level", property: "effort" },
];

export const KIND_NAMES: Record<Kind, string> = {
  text: "Chữ",
  number: "Số",
  select: "Chọn một",
  multi: "Chọn nhiều",
  date: "Ngày giờ",
  checkbox: "Checkbox",
  link: "Link",
};

/** Every column in order: the built-in ones with what tasks are linked to after the status, then the added ones. */
export const allColumns = (added: Column[], linked: LinkKey[] = []): ColumnInfo[] => [
  ...BUILT_IN.slice(0, 2),
  ...linked.map((key) => ({ key, name: LINK_NAMES[key] })),
  ...BUILT_IN.slice(2),
  ...added.map((c) => ({ key: c.id, name: c.name, property: c.kind === "select" || c.kind === "multi" ? c.id : undefined, custom: c })),
];

/** A stored number as it is read in Vietnam: a comma before the decimals, nothing between thousands. */
export const showNumber = (value: string) => value.replace(".", ",");

export const COLOR_NAMES: Record<string, string> = { gray: "Xám", purple: "Tím", blue: "Lam", green: "Lục", amber: "Hổ phách", pink: "Hồng" };

export const UNNAMED = "(Chưa đặt tên)";
export const nameOf = (title: string) => title || UNNAMED;

/** 25/04/2026, or 25/04/2026 09:00. */
export function showWhen(when: When | null) {
  if (!when) return "";
  const [y, m, d] = when.date.split("-");
  return `${d}/${m}/${y}${when.time ? ` ${when.time}` : ""}`;
}

/** What the two date inputs mean: nothing at all clears the cell; anything else is for the server to judge. */
export const whenOf = (date: string, time: string): When | null => (date || time ? { date, time: time || null } : null);

export const valuesOf = (options: Option[], property: Property) => options.filter((o) => o.property === property);
export const choicesOf = (options: Option[], property: Property) =>
  valuesOf(options, property).map((o) => ({ value: o.id, label: o.name, color: o.color }));
