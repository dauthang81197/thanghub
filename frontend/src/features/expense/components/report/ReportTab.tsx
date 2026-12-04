import { useOnBump } from "../../../../shared/hooks/useOnBump";
import { useResource } from "../../../../shared/hooks/useResource";
import { EmptyState, ErrorBanner, Skeleton } from "../../../../shared/ui";
import { getReport } from "../../api";
import { CategoryTable } from "./CategoryTable";
import { DailySpending } from "./DailySpending";
import { MonthChart } from "./MonthChart";
import { MonthTable } from "./MonthTable";

/** Several months side by side, like the dashboard sheet of the owner's workbook. */
export function ReportTab({ version }: { version: number }) {
  const { data, loadError, reload, loading } = useResource(getReport);
  useOnBump(version, () => void reload());

  const empty = data && data.total.days === 0;
  return (
    <div className="report">
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được dữ liệu, hãy thử lại.</ErrorBanner>}
      {loading && <Skeleton height={200} />}
      {empty && <EmptyState message="Chưa có khoản nào. Thêm khoản hoặc nhập từ Excel." />}
      {data && !empty && (
        <>
          <MonthTable report={data} />
          <MonthChart months={data.months} />
          <CategoryTable report={data} />
          <DailySpending report={data} />
        </>
      )}
    </div>
  );
}
