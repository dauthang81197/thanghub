/** "2026-12" shifted by delta months. */
export function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split("-").map(Number);
  const d = new Date(Date.UTC(y, m - 1 + delta, 1));
  return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}`;
}

/** "2026-12" -> "12/2026". */
export function monthLabel(month: string): string {
  const [year, mm] = month.split("-");
  return `${Number(mm)}/${year}`;
}
