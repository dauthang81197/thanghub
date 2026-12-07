import { useCallback, useEffect, useRef, useState } from "react";
import { isGone } from "../../shared/api";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { money } from "../../shared/lib/format";
import { usePrivacy } from "../../shared/privacy";
import { Button, Card, Dialog, ErrorBanner, HiddenIcon, PageHeader, ShownIcon, Skeleton, Toast } from "../../shared/ui";
import { createEntry, type Entry, type Kind, type NewEntry, updateEntry } from "./api";
import { ExportDialog } from "./components/backup/ExportDialog";
import { BudgetAlerts } from "./components/budget/BudgetAlerts";
import { CategoriesTab } from "./components/categories/CategoriesTab";
import { BalanceCard } from "./components/dashboard/BalanceCard";
import { Dashboard } from "./components/dashboard/Dashboard";
import { EntryForm } from "./components/dashboard/EntryForm";
import { AskCard } from "./components/overview/AskCard";
import { Insights } from "./components/overview/Insights";
import { PlanTab } from "./components/plan/PlanTab";
import { ImportDialog } from "./components/report/ImportDialog";
import { KIND_NAME } from "./labels";
import { shiftMonth } from "./month";
import { useExpenseData } from "./useExpenseData";
import "./expense.css";

/** The overview is the page; the plan's detail and the categories are reached from it. */
export type ExpenseTab = "overview" | "plan" | "categories";

const ENTRY_GONE = "Khoản này không còn nữa; danh sách đã được nạp lại.";

type DialogState = null | { mode: "create" } | { mode: "edit"; entry: Entry } | { mode: "import" } | { mode: "export" };

export function ExpensePage({
  tab: controlledTab,
  onTab,
  onAlerts,
  onAsk,
  dataVersion = 0,
}: {
  tab?: ExpenseTab;
  onTab?: (tab: ExpenseTab) => void;
  onAlerts?: (count: number) => void;
  /** Puts a question to the assistant; without it no questions are offered. */
  onAsk?: (question: string) => void;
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

  const { covered, reveal, cover } = usePrivacy();
  /** Importing and exporting show the salary, so they ask for the code first. */
  const openSheet = async (mode: "import" | "export") => {
    if (await reveal()) setDialog({ mode });
  };
  const givesAway = (d: DialogState) =>
    d?.mode === "import" || d?.mode === "export" || (d?.mode === "edit" && d.entry.kind === "income");
  const shownDialog = covered && givesAway(dialog) ? null : dialog;
  // The kind chosen in the open entry form.
  const formKind = useRef<Kind>("expense");
  const onKind = useCallback((kind: Kind) => void (formKind.current = kind), []);
  // Read after a save has been answered, which may be after the figures were covered.
  const coveredNow = useRef(covered);
  coveredNow.current = covered;
  useEffect(() => {
    if (!covered) return;
    // A form opened while covered stays: recording income then is the person's own typing.
    setDialog((d) => (givesAway(d) || ((d?.mode === "create" || d?.mode === "edit") && formKind.current === "income") ? null : d));
    setToast(null); // it may name an amount
  }, [covered]);

  useOnBump(dataVersion, () => void reload()); // the month shown stays
  // Goes up when this page changes entries, so the balance and the plan are worked out again.
  const [changes, setChanges] = useState(0);
  async function changed() {
    setNotice(null);
    setChanges((n) => n + 1);
    await reload();
  }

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
      const amount = coveredNow.current && entry.kind === "income" ? "" : ` ${money(entry.amount)}`;
      setToast(`Đã ghi khoản ${KIND_NAME[entry.kind].toLowerCase()}${amount}.`);
    }
    await changed();
  }

  return (
    <section className="expense-page" aria-busy={busy && !summary}>
      <PageHeader title="Chi tiêu" action={{ label: "Thêm khoản", onClick: add }} />
      <div className="expense-bar">
        {tab !== "overview" && <Button onClick={() => setTab("overview")}>‹ Về tổng quan</Button>}
        <div className="expense-tools">
          <Button
            variant="ghost"
            aria-label={covered ? "Hiện số liệu lương" : "Che số liệu lương"}
            onClick={() => (covered ? void reveal() : cover())}
          >
            {covered ? <HiddenIcon /> : <ShownIcon />}
          </Button>
        </div>
      </div>

      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được dữ liệu, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}

      {tab === "categories" ? (
        // The summary arrives with the categories: without it an empty list means "not loaded".
        <CategoriesTab categories={categories} loaded={summary !== null} loadError={loadError} onChanged={reload} />
      ) : tab === "plan" ? (
        covered ? (
          <Card className="empty">
            <p>Kế hoạch có số lương nên đang được che.</p>
            <Button onClick={() => void reveal()}>Nhập mã để xem</Button>
          </Card>
        ) : (
          <PlanTab version={dataVersion + changes} categories={categories} onSaved={reload} />
        )
      ) : (
        <>
          {budgets && <BudgetAlerts budgets={budgets} onChanged={changed} onAdd={add} />}
          <BalanceCard version={dataVersion + changes} onPlan={() => setTab("plan")} />
          <Insights version={dataVersion + changes} onPlan={() => setTab("plan")} />
          {onAsk && <AskCard onAsk={onAsk} />}
          {summary ? (
            <Dashboard
              summary={summary}
              entries={entries}
              faded={busy || loadError}
              onMonth={(delta) => setMonth(shiftMonth(summary.month, delta))}
              onAdd={add}
              onEdit={(entry) => setDialog({ mode: "edit", entry })}
              onChanged={changed}
              onGone={entryGone}
            />
          ) : (
            !loadError && <DashboardSkeleton />
          )}
          <div className="expense-more">
            <Button onClick={() => setTab("plan")}>Kế hoạch chi tiết</Button>
            <Button onClick={() => void openSheet("import")}>Nhập Excel</Button>
            <Button onClick={() => void openSheet("export")}>Xuất Excel</Button>
          </div>
        </>
      )}

      {shownDialog?.mode === "import" && (
        <ImportDialog
          onClose={() => setDialog(null)}
          onImported={async (added) => {
            setDialog(null);
            setToast(`Đã nhập ${added} khoản.`);
            await changed();
          }}
        />
      )}

      {shownDialog?.mode === "export" && <ExportDialog onClose={() => setDialog(null)} />}

      {shownDialog && (shownDialog.mode === "create" || shownDialog.mode === "edit") && (
        <Dialog title={shownDialog.mode === "edit" ? "Sửa khoản" : "Thêm khoản"} onClose={() => setDialog(null)}>
          <EntryForm
            onKind={onKind}
            categories={categories}
            initial={shownDialog.mode === "edit" ? shownDialog.entry : undefined}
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
        <Skeleton />
      </div>
      <Skeleton height={200} className="tall" />
    </div>
  );
}
