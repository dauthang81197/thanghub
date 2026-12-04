import { useState } from "react";
import { useOnBump } from "../../../../shared/hooks/useOnBump";
import { useResource } from "../../../../shared/hooks/useResource";
import { Button, Card, Dialog, ErrorBanner, Skeleton } from "../../../../shared/ui";
import { type Category, getPlan, type PlanFound, savePlan } from "../../api";
import { EmergencyCard } from "./EmergencyCard";
import { ForecastCard } from "./ForecastCard";
import { PlanForm } from "./PlanForm";
import { SpendableCard } from "./SpendableCard";
import { TodayCard } from "./TodayCard";
import { WorkbookButton } from "./WorkbookButton";

/** The savings plan: the planning sheets of the owner's workbook, worked out from assumptions and what is recorded. */
export function PlanTab({ version, categories, onSaved }: { version: number; categories: Category[]; onSaved: () => Promise<void> }) {
  const { data, loadError, reload, loading } = useResource(getPlan);
  useOnBump(version, () => void reload());
  const [editing, setEditing] = useState<{ found?: PlanFound } | null>(null);
  const plan = data?.plan ?? null;
  const overview = data?.overview ?? null;

  return (
    <div className="plan">
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được kế hoạch, hãy thử lại.</ErrorBanner>}
      {loading && <Skeleton height={200} />}
      {data && !plan && (
        <Card className="empty">
          <p>Chưa có kế hoạch. Điền từ sổ Excel hoặc nhập tay, rồi xem lại trước khi lưu.</p>
          <div className="plan-start">
            <WorkbookButton onFound={(found) => setEditing({ found })} />
            <Button onClick={() => setEditing({})}>Nhập tay</Button>
          </div>
        </Card>
      )}
      {plan && overview && (
        <>
          <div className="head-row">
            <h2>Kế hoạch tiết kiệm</h2>
            <Button onClick={() => setEditing({})}>Sửa giả định</Button>
          </div>
          <div className="cols">
            <TodayCard today={overview.today} />
            <SpendableCard spendable={overview.spendable} dues={plan.dues} />
          </div>
          <ForecastCard forecast={overview.forecast} />
          <EmergencyCard emergency={overview.emergency} plan={plan} />
          {plan.notes && (
            <Card component="section" aria-label="Quy tắc">
              <h3>Quy tắc</h3>
              <p className="plan-notes">{plan.notes}</p>
            </Card>
          )}
        </>
      )}

      {editing && (
        <Dialog title="Giả định kế hoạch" onClose={() => setEditing(null)}>
          <PlanForm
            initial={plan}
            found={editing.found}
            categories={categories}
            onCancel={() => setEditing(null)}
            onSubmit={async (draft) => {
              await savePlan(draft);
              setEditing(null);
              await Promise.all([reload(), onSaved()]);
            }}
          />
        </Dialog>
      )}
    </div>
  );
}
