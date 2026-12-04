import { money } from "../../../../shared/lib/format";
import { Card, ProgressBar } from "../../../../shared/ui";
import type { CategoryTotal } from "../../api";

export function CategoryTotals({ title, kind, items }: { title: string; kind: "expense" | "income"; items: CategoryTotal[] }) {
  if (items.length === 0) return null;
  // Percentages only size the bars and labels; the money itself comes from the server.
  const sum = items.reduce((n, i) => n + Number(i.total), 0);
  return (
    <Card>
      <h3>{title}</h3>
      <ul aria-label={title} className="cats">
        {items.map((i) => {
          const pct = sum > 0 ? Math.round((Number(i.total) / sum) * 100) : 0;
          return (
            <li key={i.categoryId}>
              <div className="row">
                <span>{i.name}</span>{" "}
                <span className="money">
                  {money(i.total)} <span className="pct">{pct}%</span>
                </span>
              </div>
              <ProgressBar percent={pct} tone={kind} />
            </li>
          );
        })}
      </ul>
    </Card>
  );
}
