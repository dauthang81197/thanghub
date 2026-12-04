import type { Option, Property, When } from "./api";

export const COLUMNS = ["Task name", "Status", "Tags", "Start date", "Due date", "Priority", "Task type", "Description", "Effort level"] as const;
/** The columns whose values the owner can edit. */
export const VALUE_COLUMNS: Partial<Record<(typeof COLUMNS)[number], Property>> = {
  Status: "status",
  Tags: "tags",
  Priority: "priority",
  "Task type": "type",
  "Effort level": "effort",
};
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
