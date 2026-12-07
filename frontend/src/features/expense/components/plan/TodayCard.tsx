import { money, showDate } from "../../../../shared/lib/format";
import { Card } from "../../../../shared/ui";
import type { PlanToday } from "../../api";
import { Figures, lastDay } from "./Figures";

export const STATUS = { ok: "Trong mức cho phép", above_usual: "Vượt mức thường ngày", over_cap: "Vượt trần tối đa" } as const;

export function TodayCard({ today }: { today: PlanToday }) {
  const tighten = today.needed !== null && Number(today.needed) < Number(today.usual);
  return (
    <Card component="section" aria-label="Hôm nay và kỳ lương này">
      <h3>Hôm nay và kỳ lương này</h3>
      <p className={`plan-status ${today.status}`}>
        <strong>{STATUS[today.status]}</strong>: hôm nay đã chi {money(today.spentToday)}.
      </p>
      <p className="hint">
        Kỳ {showDate(today.from)} đến {showDate(lastDay(today.to))}, ngày thứ {today.elapsed}/{today.days}.
      </p>
      <Figures
        rows={[
          ["Mức thường mỗi ngày", money(today.usual)],
          ["Trần mỗi ngày", money(today.cap)],
          ["Đã chi trong kỳ", money(today.spent)],
          ["Trung bình mỗi ngày", money(today.average)],
          ["Dự phóng cả kỳ", money(today.projected)],
          ["Tối đa cả kỳ", money(today.max)],
          ["Cần giữ mỗi ngày còn lại", today.needed === null ? "Đã hết kỳ" : money(today.needed)],
        ]}
      />
      <p className={`plan-status ${today.overPace ? "over_cap" : "ok"}`}>
        {today.overPace
          ? `Theo nhịp này sẽ vượt ${money(today.difference)}, ăn vào tiết kiệm.`
          : `Theo nhịp này còn dư khoảng ${money(today.difference)}.`}
      </p>
      {tighten && <p className="hint">Những ngày còn lại cần chi dưới mức thường ngày.</p>}
    </Card>
  );
}
