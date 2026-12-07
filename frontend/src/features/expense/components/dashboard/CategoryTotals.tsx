import { useState } from "react";
import { money } from "../../../../shared/lib/format";
import { Button, Card, ProgressBar } from "../../../../shared/ui";
import type { CategoryTotal } from "../../api";

const TOP = 5;

/** Where the money went, biggest first; the long tail waits behind a button. */
export function CategoryTotals({ title, items }: { title: string; items: CategoryTotal[] }) {
  const [all, setAll] = useState(false);
  if (items.length === 0) return null;
  // Percentages only size the bars and labels; the money itself comes from the server.
  const sum = items.reduce((n, i) => n + Number(i.total), 0);
  return (
    <Card>
      <h3>{title}</h3>
      <ul aria-label={title} className="cats">
        {(all ? items : items.slice(0, TOP)).map((i) => {
          const pct = sum > 0 ? Math.round((Number(i.total) / sum) * 100) : 0;
          return (
            <li key={i.categoryId}>
              <div className="row">
                <span>{i.name}</span>{" "}
                <span className="money">
                  {money(i.total)} <span className="pct">{pct}%</span>
                </span>
              </div>
              <ProgressBar percent={pct} tone="expense" />
            </li>
          );
        })}
      </ul>
      {items.length > TOP && (
        <Button variant="ghost" aria-expanded={all} onClick={() => setAll(!all)}>
          {all ? "Thu gọn" : `Xem tất cả ${items.length} danh mục`}
        </Button>
      )}
    </Card>
  );
}
