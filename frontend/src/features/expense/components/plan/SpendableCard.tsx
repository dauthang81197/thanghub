import { money, showDate } from "../../../../shared/lib/format";
import { Card } from "../../../../shared/ui";
import type { Due, Spendable } from "../../api";
import { Figures } from "./Figures";

export function SpendableCard({ spendable: s, dues }: { spendable: Spendable; dues: Due[] }) {
  return (
    <Card component="section" aria-label="Còn tiêu đến ngày lương">
      <h3>Còn tiêu đến ngày lương</h3>
      <p className="hint">
        Theo số dư ghi ngày {showDate(s.asOf)}, đến ngày lương {showDate(s.nextPayday)}.
      </p>
      {s.outdated && <p className="plan-status above_usual">Ngày lương đó đã qua. Cập nhật số dư trong "Sửa giả định".</p>}
      <Figures
        rows={[
          ["Tổng tiền hiện tại", money(s.totalMoney)],
          ["Tiết kiệm lúc ghi", money(s.savings)],
          ["Phải trả trước ngày lương", money(s.owed)],
          ["Còn tiêu được", money(s.amount)],
          [`Mỗi ngày (${s.days} ngày)`, money(s.perDay)],
        ]}
      />
      {Number(s.amount) < 0 && <p className="plan-status over_cap">Đã hết tiền tiêu được, đang lấn vào tiết kiệm hoặc thiếu để trả.</p>}
      {dues.length > 0 && (
        <ul className="dues" aria-label="Khoản phải trả">
          {dues.map((d, i) => (
            <li key={i}>
              <span>
                {d.name}
                <span className="hint">
                  {d.dueOn ? ` · hạn ${showDate(d.dueOn)}` : ""}
                  {d.paid ? " · đã trả" : ""}
                </span>
              </span>
              <span className="money">{money(d.amount)}</span>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
