import { useOnBump } from "../../../../shared/hooks/useOnBump";
import { useResource } from "../../../../shared/hooks/useResource";
import { money, showDate } from "../../../../shared/lib/format";
import { MASK, usePrivacy } from "../../../../shared/privacy";
import { Button, Card, Skeleton } from "../../../../shared/ui";
import { getBalance } from "../../api";
import { Figures } from "../plan/Figures";

type Props = { version: number; onPlan: () => void };

/** The money there is today, whatever month is shown below. It grows with the salary, so it is covered with it. */
export function BalanceCard(props: Props) {
  const { covered, reveal } = usePrivacy();
  if (!covered) return <Balance {...props} />;
  return (
    <Card component="section" aria-label="Số dư hiện tại" className="balance">
      <div className="head-row">
        <h3>Số dư hiện tại</h3>
        <Button onClick={() => void reveal()}>Nhập mã để xem</Button>
      </div>
      <p className="balance-total money">{MASK}</p>
    </Card>
  );
}

function Balance({ version, onPlan }: Props) {
  const { data, loadError, reload, loading } = useResource(getBalance);
  useOnBump(version, () => void reload());
  const b = data?.balance ?? null;

  return (
    <Card component="section" aria-label="Số dư hiện tại" className="balance">
      <div className="head-row">
        <h3>Số dư hiện tại</h3>
        {data && <Button onClick={onPlan}>{b ? "Sửa mốc" : "Lập kế hoạch"}</Button>}
      </div>
      {/* Quiet, so a server that is down is announced once, by the page. */}
      {loadError && (
        <p className="hint">
          Không tải được số dư. <Button variant="ghost" onClick={() => void reload()}>Tải lại số dư</Button>
        </p>
      )}
      {loading && <Skeleton />}
      {data && !b && <p className="hint">Chưa có mốc số dư. Lập kế hoạch và ghi số tiền đang có, app sẽ tính tiếp từ đó.</p>}
      {b && (
        <>
          <p className="balance-total money">{money(b.total)}</p>
          <Figures
            rows={[
              ["Trong đó tiết kiệm", money(b.savings)],
              ["Ngoài tiết kiệm", money(b.free)],
            ]}
          />
          <p className="hint">
            Mốc ngày {showDate(b.since)}: {money(b.recorded)}. Sau ngày đó thu {money(b.income)}, chi {money(b.expense)}.
          </p>
        </>
      )}
    </Card>
  );
}
