import { useState } from "react";
import { money, showDate } from "../../../../shared/lib/format";
import { Card, SelectField } from "../../../../shared/ui";
import type { Report } from "../../api";
import { monthLabel } from "../../month";

/** Spending of each day of one month, the newest month first shown. Days without spending stay, so gaps show. */
export function DailySpending({ report }: { report: Report }) {
  const [chosen, setChosen] = useState<string>();
  const month = report.months.find((m) => m.month === chosen) ?? report.months[report.months.length - 1];
  const key = month.month ?? "";
  const spent = new Map(report.days.map((d) => [d.date, d.expense]));
  const days = Array.from({ length: month.days }, (_, i) => `${key}-${String(i + 1).padStart(2, "0")}`);
  const largest = Math.max(1, ...days.map((d) => Number(spent.get(d) ?? 0)));
  return (
    <Card>
      <div className="daily-head">
        <h3>Chi theo ngày</h3>
        <SelectField
          label="Tháng"
          options={report.months.map((m) => ({ value: m.month ?? "", label: monthLabel(m.month ?? "") }))}
          value={key}
          onValueChange={setChosen}
        />
      </div>
      <p>
        Trung bình <span className="money">{money(month.dailyExpense)}</span> một ngày, trong {month.days} ngày.
      </p>
      <ul className="daily" aria-label={`Chi theo ngày, tháng ${monthLabel(key)}`}>
        {days.map((d) => {
          const amount = spent.get(d);
          return (
            <li key={d} className="bar-row">
              <span className="bar-name">{showDate(d).slice(0, 5)}</span>
              <span className="bar-lane" aria-hidden="true">
                {amount && <span className="bar expense" style={{ width: `${(Number(amount) / largest) * 100}%` }} />}
              </span>
              <span className="money bar-figure">{amount ? money(amount) : "–"}</span>
            </li>
          );
        })}
      </ul>
    </Card>
  );
}
