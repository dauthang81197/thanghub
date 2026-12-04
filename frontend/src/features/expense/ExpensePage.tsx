import { useEffect, useRef, useState } from "react";
import { isGone } from "../../shared/api";
import { money } from "../../shared/lib/format";
import { Dialog, ErrorBanner, NavTabs, PageHeader, Skeleton, Toast } from "../../shared/ui";
import { createEntry, type Entry, type NewEntry, updateEntry } from "./api";
import { CategoriesTab } from "./components/categories/CategoriesTab";
import { Dashboard } from "./components/dashboard/Dashboard";
import { EntryForm } from "./components/dashboard/EntryForm";
import { GoalsPanel } from "./components/goals/GoalsPanel";
import { shiftMonth } from "./month";
import { useExpenseData } from "./useExpenseData";
import "./expense.css";

export type ExpenseTab = "overview" | "categories" | "goals";

const TABS: { value: ExpenseTab; label: string }[] = [
  { value: "overview", label: "Tổng quan" },
  { value: "categories", label: "Danh mục" },
  { value: "goals", label: "Mục tiêu" },
];
const ENTRY_GONE = "Khoản này không còn nữa; danh sách đã được nạp lại.";

type DialogState = null | { mode: "create" } | { mode: "edit"; entry: Entry };

export function ExpensePage({
  tab: controlledTab,
  onTab,
  onAlerts,
  dataVersion = 0,
}: {
  tab?: ExpenseTab;
  onTab?: (tab: ExpenseTab) => void;
  onAlerts?: (count: number) => void;
  /** Goes up when data was changed from outside the page. */
  dataVersion?: number;
} = {}) {
  const [innerTab, setInnerTab] = useState<ExpenseTab>("overview");
  const tab = controlledTab ?? innerTab;
  const setTab = onTab ?? setInnerTab;

  const [month, setMonth] = useState<string | undefined>(undefined);
  const { categories, entries, summary, budgets, loadError, busy, reload } = useExpenseData(month, onAlerts);
  const [notice, setNotice] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [dialog, setDialog] = useState<DialogState>(null);
  const add = () => setDialog({ mode: "create" });

  const seenVersion = useRef(dataVersion);
  useEffect(() => {
    if (seenVersion.current === dataVersion) return;
    seenVersion.current = dataVersion;
    void reload(); // the month shown stays
  }, [dataVersion, reload]);

  // `n` opens the add-entry dialog unless the person is typing somewhere.
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.key !== "n" || e.ctrlKey || e.metaKey || e.altKey || dialog) return;
      const el = e.target as HTMLElement | null;
      if (el && /^(INPUT|SELECT|TEXTAREA)$/.test(el.tagName)) return;
      e.preventDefault();
      setDialog({ mode: "create" });
    }
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [dialog]);

  async function entryGone() {
    setNotice(ENTRY_GONE);
    await reload();
  }

  async function saveEntry(entry: NewEntry, again: boolean) {
    if (dialog?.mode === "edit") {
      try {
        await updateEntry(dialog.entry.id, entry);
      } catch (err) {
        if (!isGone(err)) throw err;
        setDialog(null);
        await entryGone();
        return;
      }
      setDialog(null);
      setToast("Đã lưu thay đổi.");
    } else {
      await createEntry(entry);
      if (!again) setDialog(null);
      setToast(`Đã ghi khoản ${entry.kind === "income" ? "thu" : "chi"} ${money(entry.amount)}.`);
    }
    setNotice(null);
    await reload();
  }

  return (
    <section className="expense-page" aria-busy={busy && !summary}>
      <PageHeader title="Chi tiêu" action={{ label: "Thêm khoản", onClick: add }} />
      <NavTabs className="section-tabs" options={TABS} value={tab} onChange={setTab} />

      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được dữ liệu, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}

      {tab === "goals" ? (
        <GoalsPanel key={dataVersion} />
      ) : tab === "categories" ? (
        // The summary arrives with the categories: without it an empty list means "not loaded".
        <CategoriesTab categories={categories} loaded={summary !== null} loadError={loadError} onChanged={reload} />
      ) : summary ? (
        <Dashboard
          summary={summary}
          budgets={budgets}
          categories={categories}
          entries={entries}
          faded={busy || loadError}
          onMonth={(delta) => setMonth(shiftMonth(summary.month, delta))}
          onAdd={add}
          onEdit={(entry) => setDialog({ mode: "edit", entry })}
          onChanged={async () => {
            setNotice(null);
            await reload();
          }}
          onGone={entryGone}
        />
      ) : (
        !loadError && <DashboardSkeleton />
      )}

      {dialog && (
        <Dialog title={dialog.mode === "edit" ? "Sửa khoản" : "Thêm khoản"} onClose={() => setDialog(null)}>
          <EntryForm
            categories={categories}
            initial={dialog.mode === "edit" ? dialog.entry : undefined}
            onSubmit={saveEntry}
            onCancel={() => setDialog(null)}
            onNeedCategory={() => {
              setDialog(null);
              setTab("categories");
            }}
          />
        </Dialog>
      )}

      {toast && <Toast message={toast} onDone={() => setToast(null)} />}
    </section>
  );
}

function DashboardSkeleton() {
  return (
    <div className="skeleton" aria-hidden="true">
      <div className="stats">
        <Skeleton />
        <Skeleton />
        <Skeleton />
      </div>
      <Skeleton height={200} className="tall" />
    </div>
  );
}
