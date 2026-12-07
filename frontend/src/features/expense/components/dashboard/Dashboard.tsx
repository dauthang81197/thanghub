import type { Entry, Summary } from "../../api";
import { CategoryTotals } from "./CategoryTotals";
import { EntryList } from "./EntryList";
import { MonthBar } from "./MonthBar";
import { StatCards } from "./StatCards";

/** One month: its totals, where the money went and the entries themselves. */
export function Dashboard({
  summary,
  entries,
  faded,
  onMonth,
  onAdd,
  onEdit,
  onChanged,
  onGone,
}: {
  summary: Summary;
  entries: Entry[];
  faded: boolean;
  onMonth: (delta: number) => void;
  onAdd: () => void;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  return (
    <div className={faded ? "dashboard faded" : "dashboard"}>
      <MonthBar month={summary.month} onMonth={onMonth} />
      <StatCards summary={summary} />
      <CategoryTotals title="Tốn tiền nhất" items={summary.expenseByCategory} />
      <EntryList entries={entries} onAdd={onAdd} onEdit={onEdit} onChanged={onChanged} onGone={onGone} />
    </div>
  );
}
