import { money, percent, showDate } from "../../../../shared/lib/format";
import { Card, ProgressBar } from "../../../../shared/ui";
import type { Emergency, Plan } from "../../api";
import { Figures } from "./Figures";

const vi = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 1 });
const months = (value: string | null) => (value === null ? "–" : `${vi.format(Number(value))} tháng`);
const reached = (date: string | null) => (date === null ? "Chưa đạt trong 12 kỳ lương tới" : showDate(date));

export function EmergencyCard({ emergency: e, plan }: { emergency: Emergency; plan: Plan }) {
  return (
    <Card component="section" aria-label="Quỹ dự phòng">
      <h3>Quỹ dự phòng</h3>
      <Figures
        rows={[
          ["Tiết kiệm hiện có", money(e.savings)],
          [`Mục tiêu (${plan.emergencyMonths} tháng)`, money(e.target)],
          ["Chi thiết yếu mỗi tháng", money(e.essential)],
          ["Mức tối thiểu khi siết chi", money(e.minimum)],
          ["Đủ sống", months(e.months)],
          ["Đạt mục tiêu", e.percent === null ? "–" : percent(e.percent)],
          ["Còn thiếu", money(e.gap)],
          ["Ngày đạt, có thưởng", Number(e.target) === 0 ? "–" : reached(e.reachedWithBonus)],
          ["Ngày đạt, không thưởng", Number(e.target) === 0 ? "–" : reached(e.reachedWithout)],
        ]}
      />
      {e.percent !== null && <ProgressBar percent={Number(e.percent)} tone="income" />}
      <h4>Các mốc lương tới</h4>
      <div className="table-scroll" role="region" aria-label="Bảng các mốc lương tới" tabIndex={0}>
        <table aria-label="Các mốc lương tới">
          <thead>
            <tr>
              {["Mốc", "Gửi thêm", "Thưởng", "Chi Tết", "Có thưởng", "Đủ sống", "% mục tiêu", "Không thưởng", "Đủ sống"].map((h, i) => (
                <th scope="col" key={i}>
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {e.milestones.map((m, i) => (
              <tr key={m.date}>
                <th scope="row">{i === 0 ? "Hiện tại" : showDate(m.date)}</th>
                <td className="money">{money(m.transfer)}</td>
                <td className="money">{money(m.bonus)}</td>
                <td className="money">{money(m.tetSpend)}</td>
                <td className="money">
                  {money(m.withBonus)}
                  {m.withBonusReached ? " · đạt" : ""}
                </td>
                <td>{months(m.withBonusMonths)}</td>
                <td>{m.withBonusPercent === null ? "–" : percent(m.withBonusPercent)}</td>
                <td className="money">
                  {money(m.without)}
                  {m.withoutReached ? " · đạt" : ""}
                </td>
                <td>{months(m.withoutMonths)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  );
}
