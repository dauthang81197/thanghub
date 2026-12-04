import type { ReactNode } from "react";

/** Named figures, one to a line. */
export function Figures({ rows }: { rows: [label: string, value: ReactNode][] }) {
  return (
    <dl className="figures">
      {rows.map(([label, value]) => (
        <div key={label}>
          <dt>{label}</dt>
          <dd className="money">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** "2026-12-05" -> "05/12". */
export const shortDate = (iso: string) => iso.split("-").slice(1).reverse().join("/");

/** A period runs up to, not including, `to`; people read its last day. */
export function lastDay(to: string) {
  const day = new Date(`${to}T00:00:00Z`);
  day.setUTCDate(day.getUTCDate() - 1);
  return day.toISOString().slice(0, 10);
}
