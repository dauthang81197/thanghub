import { addDays, addMonths, monthLabel, monthOf, weekOf, weeksOf } from "./month";
import { dayLabel } from "./labels";

export type Mode = "month" | "week" | "day";
export const MODES: { value: Mode; label: string }[] = [
  { value: "month", label: "Tháng" },
  { value: "week", label: "Tuần" },
  { value: "day", label: "Ngày" },
];
export const UNIT: Record<Mode, string> = { month: "Tháng", week: "Tuần", day: "Ngày" };

/** How it is looked at, which month the month grid shows, and the day picked. */
export type View = { mode: Mode; month: string; day: string };

const KEY = "thanghub.calendar.mode";
const isMode = (value: unknown): value is Mode => MODES.some((m) => m.value === value);

function chosenBefore(): Mode {
  try {
    const kept = window.localStorage.getItem(KEY);
    return isMode(kept) ? kept : "month";
  } catch {
    return "month"; // storage may be closed to the page
  }
}

export function chooseMode(mode: Mode) {
  try {
    window.localStorage.setItem(KEY, mode);
  } catch {
    // The choice then lasts only as long as this page.
  }
}

/** This entry of the browser's history comes first, so Back returns to it; then the last way of looking. */
export function remembered(today: string): View {
  const kept = (window.history.state as { calendar?: Partial<View> } | null)?.calendar;
  return { mode: isMode(kept?.mode) ? kept.mode : chosenBefore(), month: kept?.month ?? monthOf(today), day: kept?.day ?? today };
}

export const switchTo = (view: View, mode: Mode): View => ({ mode, day: view.day, month: monthOf(view.day) });

/** One month, week or day earlier or later. A newly shown month picks today if it holds it, else its first day. */
export function stepped(view: View, by: number, today: string): View {
  if (view.mode === "month") {
    const month = addMonths(view.month, by);
    return { ...view, month, day: month === monthOf(today) ? today : `${month}-01` };
  }
  const day = addDays(view.day, view.mode === "week" ? 7 * by : by);
  return { ...view, day, month: monthOf(day) };
}

export const atToday = (view: View, today: string): View => ({ ...view, day: today, month: monthOf(today) });

/** The days whose events are needed. */
export function datesOf(view: View) {
  if (view.mode === "month") return weeksOf(view.month).flat();
  return view.mode === "week" ? weekOf(view.day) : [view.day];
}

const short = (date: string) => `${date.slice(8)}/${date.slice(5, 7)}`;

export function titleOfView(view: View) {
  if (view.mode === "month") return monthLabel(view.month);
  if (view.mode === "day") return dayLabel(view.day);
  const week = weekOf(view.day);
  const [first, last] = [week[0], week[6]];
  const year = (d: string) => d.slice(0, 4);
  return `${short(first)}${year(first) === year(last) ? "" : `/${year(first)}`} – ${short(last)}/${year(last)}`;
}
