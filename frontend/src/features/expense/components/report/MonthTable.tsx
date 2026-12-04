import { money, percent, signedMoney } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Card } from "../../../../shared/ui";
import type { Report, ReportRow } from "../../api";
import { monthLabel } from "../../month";

export function MonthTable({ report }: { report: Report }) {
  return (
    <Card>
      <h3 id="report-months">Theo tháng</h3>
      <div className="table-scroll" role="region" aria-labelledby="report-months" tabIndex={0}>
        <table aria-labelledby="report-months">
          <thead>
            <tr>
              <th scope="col">Tháng</th>
              <th scope="col">Thu</th>
              <th scope="col">Chi</th>
              <th scope="col">Tiết kiệm (gửi − rút)</th>
              <th scope="col">Tiết kiệm / thu</th>
              <th scope="col">Chi TB / ngày</th>
              <th scope="col">Số ngày</th>
            </tr>
          </thead>
          <tbody>
            {report.months.map((m) => (
              <Line key={m.month} label={monthLabel(m.month ?? "")} row={m} />
            ))}
          </tbody>
          <tfoot>
            <Line label="Tổng" row={report.total} />
          </tfoot>
        </table>
      </div>
      <p className="hint">Tháng có khoản mới nhất chỉ tính số ngày đến ngày của khoản đó.</p>
    </Card>
  );
}

function Line({ label, row }: { label: string; row: ReportRow }) {
  const { covered } = usePrivacy();
  return (
    <tr>
      <th scope="row">{label}</th>
      <td className="money income">{covered ? MASK : money(row.income)}</td>
      <td className="money expense">{money(row.expense)}</td>
      <td className="money saving">{signedMoney(row.netSaving)}</td>
      <td>{covered ? MASK : row.savingRate === null ? "–" : percent(row.savingRate)}</td>
      <td className="money">{money(row.dailyExpense)}</td>
      <td>{row.days}</td>
    </tr>
  );
}
