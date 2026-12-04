import { money, showDate, signedMoney } from "../../../../shared/lib/format";
import { Card } from "../../../../shared/ui";
import type { Period, PlanOverview } from "../../api";
import { Figures, lastDay, shortDate } from "./Figures";

export function ForecastCard({ forecast: { periods, total, tet } }: { forecast: PlanOverview["forecast"] }) {
  return (
    <Card component="section" aria-label="Dự báo đến Tết">
      <h3 id="plan-forecast">Dự báo đến Tết</h3>
      {periods.length === 0 ? (
        <p>Không còn kỳ lương nào trước Tết. Sửa "Ngày mùng 1 Tết" trong "Sửa giả định".</p>
      ) : (
        <>
          <div className="table-scroll" role="region" aria-label="Bảng dự báo đến Tết" tabIndex={0}>
            <table aria-labelledby="plan-forecast">
              <thead>
                <tr>
                  {["Kỳ lương", "Số ngày", "Lương", "Tiền nhà", "Tiết kiệm", "Dự kiến chi", "Còn dư", "Chi thực tế", "Dư thực tế", "Chênh lệch"].map((h) => (
                    <th scope="col" key={h}>
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {periods.map((p) => (
                  <Line key={p.from} label={`${shortDate(p.from!)} – ${shortDate(lastDay(p.to!))}`} period={p} />
                ))}
              </tbody>
              <tfoot>
                <Line label="Tổng" period={total} />
              </tfoot>
            </table>
          </div>
          <p className="hint">Tổng thực tế chỉ cộng các kỳ đã bắt đầu. Kỳ đang chạy tính đến những khoản đã ghi.</p>
        </>
      )}
      <h4>Dịp Tết (kỳ lương {showDate(tet.payday)})</h4>
      <Figures
        rows={[
          ["Lương", money(tet.salary)],
          ["Thưởng Tết", money(tet.bonus)],
          ["Ngân sách chi Tết", money(tet.budget)],
          ["Còn dư sau Tết", money(tet.left)],
          ["Tổng gom được đến hết Tết", money(tet.gathered)],
        ]}
      />
    </Card>
  );
}

const maybe = (value: string | null, format: (v: string) => string = money) => (value === null ? "–" : format(value));

function Line({ label, period: p }: { label: string; period: Period }) {
  return (
    <tr>
      <th scope="row">{label}</th>
      <td>{p.days}</td>
      <td className="money">{money(p.income)}</td>
      <td className="money">{money(p.rent)}</td>
      <td className="money">{money(p.saving)}</td>
      <td className="money">{money(p.expected)}</td>
      <td className="money">{money(p.left)}</td>
      <td className="money">{maybe(p.actual)}</td>
      <td className="money">{maybe(p.actualLeft)}</td>
      <td className="money">{maybe(p.difference, signedMoney)}</td>
    </tr>
  );
}
