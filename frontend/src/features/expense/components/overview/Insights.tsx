import { useOnBump } from "../../../../shared/hooks/useOnBump";
import { useResource } from "../../../../shared/hooks/useResource";
import { money, percent } from "../../../../shared/lib/format";
import { usePrivacy } from "../../../../shared/privacy";
import { Button, Card, ProgressBar, Skeleton } from "../../../../shared/ui";
import { type Emergency, getPlan, type Goal, listGoals, type PlanToday } from "../../api";
import { Figures } from "../plan/Figures";
import { STATUS } from "../plan/TodayCard";

type Props = { version: number; onPlan: () => void };
type Goals = ReturnType<typeof useResource<Goal[]>>;

/** How to spend from here and how far the saving has got. The plan's figures come from the salary, so they are covered with it. */
export function Insights({ version, onPlan }: Props) {
  const { covered, reveal } = usePrivacy();
  const goals = useResource(listGoals);
  useOnBump(version, () => void goals.reload());
  if (!covered) return <Planned version={version} onPlan={onPlan} goals={goals} />;
  return (
    <div className="cols insights">
      <Card component="section" aria-label="Nên tiêu thế nào">
        <h3>Nên tiêu thế nào</h3>
        <p className="hint">Gợi ý này tính từ lương nên đang được che.</p>
        <Button onClick={() => void reveal()}>Mở bằng mã</Button>
      </Card>
      <Savings goals={goals} />
    </div>
  );
}

function Planned({ version, onPlan, goals }: Props & { goals: Goals }) {
  const { data, loadError, reload, loading } = useResource(getPlan);
  useOnBump(version, () => void reload());
  const overview = data?.overview ?? null;
  return (
    <div className="cols insights">
      <Card component="section" aria-label="Nên tiêu thế nào">
        <div className="head-row">
          <h3>Nên tiêu thế nào</h3>
          {data && <Button onClick={onPlan}>{overview ? "Chi tiết" : "Mở kế hoạch"}</Button>}
        </div>
        {/* Quiet, so a server that is down is announced once, by the page. */}
        {loadError && (
          <p className="hint">
            Không tải được kế hoạch. <Button variant="ghost" onClick={() => void reload()}>Tải lại kế hoạch</Button>
          </p>
        )}
        {loading && <Skeleton />}
        {data && !overview && <p className="hint">Chưa có kế hoạch. Nhập lương, ngày lương và mức chi mỗi ngày để được gợi ý.</p>}
        {overview && <Advice today={overview.today} />}
      </Card>
      <Savings goals={goals} emergency={overview?.emergency} />
    </div>
  );
}

function Advice({ today }: { today: PlanToday }) {
  return (
    <>
      <p className={`plan-status ${today.status}`}>
        <strong>{STATUS[today.status]}</strong>: hôm nay đã chi {money(today.spentToday)}.
      </p>
      <Figures
        rows={[
          ["Mức thường mỗi ngày", money(today.usual)],
          ["Cần giữ mỗi ngày còn lại", today.needed === null ? "Đã hết kỳ" : money(today.needed)],
        ]}
      />
      <p className={`plan-status ${today.overPace ? "over_cap" : "ok"}`}>
        {today.overPace
          ? `Theo nhịp này sẽ vượt ${money(today.difference)}, ăn vào tiết kiệm.`
          : `Theo nhịp này còn dư khoảng ${money(today.difference)}.`}
      </p>
    </>
  );
}

function Savings({ goals: { data, loadError, reload, loading }, emergency }: { goals: Goals; emergency?: Emergency }) {
  const goals = Array.isArray(data) ? data : [];
  const fund = emergency && Number(emergency.target) > 0 ? emergency : null;
  return (
    <Card component="section" aria-label="Tiết kiệm">
      <h3>Tiết kiệm</h3>
      {loadError && (
        <p className="hint">
          Không tải được mục tiêu. <Button variant="ghost" onClick={() => void reload()}>Tải lại mục tiêu</Button>
        </p>
      )}
      {loading && <Skeleton />}
      <ul className="cats" aria-label="Tiến độ tiết kiệm">
        {fund && (
          <Progress name="Quỹ dự phòng" saved={fund.savings} target={fund.target} done={Number(fund.percent ?? 0)} />
        )}
        {goals.map((g) => (
          <Progress key={g.id} name={g.name} saved={g.saved} target={g.target} done={g.percent} />
        ))}
      </ul>
      {data && goals.length === 0 && !fund && <p className="hint">Chưa có mục tiêu. Nhắn trợ lý, ví dụ "tạo mục tiêu mua laptop 20 triệu".</p>}
    </Card>
  );
}

function Progress({ name, saved, target, done }: { name: string; saved: string; target: string; done: number }) {
  return (
    <li>
      <div className="row">
        <span>{name}</span> <span className="money">{percent(String(done))}</span>
      </div>
      <p className="hint money">
        {money(saved)} / {money(target)}
      </p>
      <ProgressBar percent={done} tone="income" />
    </li>
  );
}
