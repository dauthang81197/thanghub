export type Mode = "month" | "week" | "day" | "agenda";
export const MODES: Mode[] = ["day", "week", "month", "agenda"];

/** How it is looked at and the day the shown range is built around. */
export type View = { mode: Mode; day: string };

const KEY = "thanghub.calendar.mode";
const isMode = (value: unknown): value is Mode => MODES.includes(value as Mode);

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
  return { mode: isMode(kept?.mode) ? kept.mode : chosenBefore(), day: kept?.day ?? today };
}
