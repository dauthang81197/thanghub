import { money, percent, signedMoney } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Card } from "../../../../shared/ui";
import type { Summary } from "../../api";

const balanceTone = (amount: string) => (Number(amount) > 0 ? "income" : Number(amount) < 0 ? "expense" : "zero");

export function StatCards({ summary }: { summary: Summary }) {
  const { covered } = usePrivacy();
  const stats = [
    { label: "Tổng thu", value: covered ? MASK : money(summary.totalIncome), tone: "income" },
    { label: "Tổng chi", value: money(summary.totalExpense), tone: "expense" },
    // Its colour alone would tell whether income beat spending.
    { label: "Chênh lệch", value: covered ? MASK : signedMoney(summary.balance), tone: covered ? "zero" : balanceTone(summary.balance) },
    {
      label: "Tiết kiệm (gửi − rút)",
      value: signedMoney(summary.netSaving),
      tone: Number(summary.netSaving) === 0 ? "zero" : "saving",
      extra: covered || summary.savingRate === null ? undefined : `${percent(summary.savingRate)} thu nhập`,
    },
  ];
  return (
    <dl className="stats" aria-label="Tổng của tháng">
      {stats.map((s) => (
        <Card key={s.label} className="stat">
          <dt>{s.label}</dt>
          <dd className={`money ${s.tone}`}>{s.value}</dd>
          {s.extra && <dd className="stat-extra">{s.extra}</dd>}
        </Card>
      ))}
    </dl>
  );
}
