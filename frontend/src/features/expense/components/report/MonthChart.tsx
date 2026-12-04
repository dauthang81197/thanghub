import { money, signedMoney } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Card } from "../../../../shared/ui";
import type { ReportRow } from "../../api";
import { monthLabel } from "../../month";

/** Income, spending and saving of each month on one shared scale. Every bar carries its name and figure. */
export function MonthChart({ months }: { months: ReportRow[] }) {
  const { covered } = usePrivacy();
  // A covered income is left out of the scale too: the length of the other bars would give it away.
  const largest = Math.max(1, ...months.flatMap((m) => [covered ? 0 : Number(m.income), Number(m.expense), Math.abs(Number(m.netSaving))]));
  const width = (amount: string) => `${(Math.abs(Number(amount)) / largest) * 100}%`;
  return (
    <Card>
      <h3>Thu, chi, tiết kiệm</h3>
      <ul className="month-chart" aria-label="Thu, chi, tiết kiệm theo tháng">
        {months.map((m) => {
          const takenOut = Number(m.netSaving) < 0;
          return (
            <li key={m.month}>
              <h4>Tháng {monthLabel(m.month ?? "")}</h4>
              <Bar name="Thu" figure={covered ? MASK : money(m.income)} width={covered ? "0%" : width(m.income)} tone="income" />
              <Bar name="Chi" figure={money(m.expense)} width={width(m.expense)} tone="expense" />
              <Bar name={takenOut ? "Rút ròng" : "Tiết kiệm"} figure={signedMoney(m.netSaving)} width={width(m.netSaving)} tone={takenOut ? "taken" : "saving"} />
            </li>
          );
        })}
      </ul>
    </Card>
  );
}

function Bar({ name, figure, width, tone }: { name: string; figure: string; width: string; tone: "income" | "expense" | "saving" | "taken" }) {
  return (
    <div className="bar-row">
      <span className="bar-name">{name}</span>
      <span className="bar-lane" aria-hidden="true">
        <span className={`bar ${tone}`} style={{ width }} />
      </span>
      <span className="money bar-figure">{figure}</span>
    </div>
  );
}
