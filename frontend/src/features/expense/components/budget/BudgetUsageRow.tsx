import { money } from "../../../../shared/lib/format";
import { Badge, ProgressBar } from "../../../../shared/ui";
import type { BudgetUsage } from "../../api";

export function BudgetUsageRow({ usage, label }: { usage: BudgetUsage; label?: string }) {
  const over = Number(usage.remaining) < 0;
  return (
    <li>
      <div className="row">
        <span>
          {label ?? usage.name}
          {usage.archived && <Badge tone="muted" label="Đã lưu trữ" />}
        </span>
        <span className="money">
          {money(usage.spent)} / {money(usage.amount)} <span className="pct">{usage.percent}%</span>
        </span>
      </div>
      <ProgressBar percent={usage.percent} tone={over ? "expense" : usage.percent >= 80 ? "warn" : "income"} />
      <p className="hint">{over ? `Vượt ${money(-Number(usage.remaining))}` : `Còn lại ${money(usage.remaining)}`}</p>
    </li>
  );
}
