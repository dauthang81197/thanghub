import { money, percent } from "../../../../shared/lib/format";
import { Card } from "../../../../shared/ui";
import type { Report } from "../../api";
import { monthLabel } from "../../month";

export function CategoryTable({ report }: { report: Report }) {
  if (report.categories.length === 0) return null;
  return (
    <Card>
      <h3 id="report-categories">Chi theo danh mục</h3>
      <div className="table-scroll" role="region" aria-labelledby="report-categories" tabIndex={0}>
        <table aria-labelledby="report-categories">
          <thead>
            <tr>
              <th scope="col">Danh mục</th>
              {report.months.map((m) => (
                <th scope="col" key={m.month}>
                  {monthLabel(m.month ?? "")}
                </th>
              ))}
              <th scope="col">Tổng</th>
              <th scope="col">% tổng chi</th>
              <th scope="col">TB / tháng</th>
            </tr>
          </thead>
          <tbody>
            {report.categories.map((c) => (
              <tr key={c.categoryId}>
                <th scope="row">{c.name}</th>
                {c.byMonth.map((amount, i) => (
                  <td className="money" key={report.months[i].month}>
                    {money(amount)}
                  </td>
                ))}
                <td className="money">{money(c.total)}</td>
                <td>{c.share === null ? "–" : percent(c.share)}</td>
                <td className="money">{money(c.monthlyAverage)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th scope="row">Tổng chi</th>
              {report.months.map((m) => (
                <td className="money" key={m.month}>
                  {money(m.expense)}
                </td>
              ))}
              <td className="money">{money(report.total.expense)}</td>
              <td />
              <td />
            </tr>
          </tfoot>
        </table>
      </div>
    </Card>
  );
}
