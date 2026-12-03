import type { ReactNode } from "react";
import { Card } from "../../../../shared/ui";

/** One line of the alert list. The list itself is the live region, so a line has no role of its own. */
export default function Notice({ level, action, children }: { level: "near" | "over" | "unusual" | "remind"; action: ReactNode; children: ReactNode }) {
  return (
    <Card className={`alert ${level}`}>
      <span>{children}</span>
      {action}
    </Card>
  );
}
