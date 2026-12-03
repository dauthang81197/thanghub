import { Button } from "../../../../shared/ui";
import { monthLabel } from "../../month";

export function MonthBar({ month, onMonth }: { month: string; onMonth: (delta: number) => void }) {
  return (
    <nav
      className="monthbar"
      aria-label="Chọn tháng"
      onKeyDown={(e) => {
        if (e.key === "ArrowLeft") onMonth(-1);
        if (e.key === "ArrowRight") onMonth(1);
      }}
    >
      <Button aria-label="Tháng trước" onClick={() => onMonth(-1)}>
        ‹
      </Button>
      <h2>Tháng {monthLabel(month)}</h2>
      <Button aria-label="Tháng sau" onClick={() => onMonth(1)}>
        ›
      </Button>
    </nav>
  );
}
