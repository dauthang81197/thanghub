import { type FormEvent, Fragment, useCallback, useEffect, useRef, useState } from "react";
import { BudgetAlerts, BudgetCard, IncomeGoalCard } from "./BudgetPanel";
import CategoryManager from "./CategoryManager";
import AmountPreview from "./AmountPreview";
import Dialog, { useDialogSaved } from "./Dialog";
import GoalsPanel from "./GoalsPanel";
import {
  type Budgets,
  type Category,
  type CategoryTotal,
  type Entry,
  FieldError,
  type Summary,
  type Kind,
  createCategory,
  createEntry,
  deleteEntry,
  getBudgets,
  getSummary,
  listCategories,
  listEntries,
  type NewEntry,
  updateEntry,
} from "./expenseApi";
import useConfirm from "./useConfirm";

export type ExpenseTab = "overview" | "categories" | "goals";

const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
const KIND_LABEL: Record<Kind, string> = { expense: "Chi", income: "Thu" };

function errorOf(e: unknown): { field?: string; message: string } {
  return e instanceof FieldError ? { field: e.field, message: e.message } : { message: "Có lỗi xảy ra, hãy thử lại." };
}

/** "2026-12" shifted by delta months. */
function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split("-").map(Number);
  const d = new Date(Date.UTC(y, m - 1 + delta, 1));
  return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}`;
}

const money = (amount: string) => `${vnd.format(Number(amount))} ₫`;
const signedMoney = (amount: string) => (Number(amount) > 0 ? `+${money(amount)}` : money(amount));
const balanceClass = (amount: string) => (Number(amount) > 0 ? "income" : Number(amount) < 0 ? "expense" : "zero");
/** "2026-12-02" -> "02/12/2026" for display only. */
const showDate = (iso: string) => iso.split("-").reverse().join("/");

type DialogState = null | { mode: "create" } | { mode: "edit"; entry: Entry };

export default function ExpensePage({
  tab: controlledTab,
  onTab,
  onAlerts,
}: { tab?: ExpenseTab; onTab?: (tab: ExpenseTab) => void; onAlerts?: (count: number) => void } = {}) {
  const [innerTab, setInnerTab] = useState<ExpenseTab>("overview");
  const tab = controlledTab ?? innerTab;
  const setTab = onTab ?? setInnerTab;

  const [categories, setCategories] = useState<Category[]>([]);
  const [entries, setEntries] = useState<Entry[]>([]);
  const [summary, setSummary] = useState<Summary | null>(null);
  const [budgets, setBudgets] = useState<Budgets | null>(null);
  // undefined lets the server choose the current month (Vietnam time).
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [loadError, setLoadError] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [dialog, setDialog] = useState<DialogState>(null);

  const latest = useRef(0);
  // Kept in a ref so a new callback each render never re-triggers loading.
  const alertsRef = useRef(onAlerts);
  alertsRef.current = onAlerts;

  const reload = useCallback(async () => {
    const request = ++latest.current;
    setBusy(true);
    try {
      // Budgets are extra: if they fail to load the dashboard still shows.
      const [c, e, s, b] = await Promise.all([
        listCategories(),
        listEntries(month),
        getSummary(month),
        getBudgets(month).catch(() => null),
      ]);
      if (request !== latest.current) return; // a newer month was asked for meanwhile
      setCategories(c);
      setEntries(e);
      setSummary(s);
      setBudgets(b && Array.isArray(b.categories) ? b : null);
      alertsRef.current?.(b && Array.isArray(b.alerts) ? b.alerts.length : 0);
      setLoadError(false);
    } catch {
      if (request === latest.current) setLoadError(true);
    } finally {
      if (request === latest.current) setBusy(false);
    }
  }, [month]);

  useEffect(() => {
    void reload();
  }, [reload]);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 4000);
    return () => clearTimeout(t);
  }, [toast]);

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

  const isGone = (err: unknown) => err instanceof FieldError && err.status === 404;

  async function saveEntry(entry: NewEntry, again: boolean) {
    if (dialog?.mode === "edit") {
      try {
        await updateEntry(dialog.entry.id, entry);
      } catch (err) {
        if (isGone(err)) {
          setDialog(null);
          setNotice("Khoản này không còn nữa; danh sách đã được nạp lại.");
          await reload();
          return;
        }
        throw err;
      }
      setDialog(null);
      setNotice(null);
      setToast("Đã lưu thay đổi.");
    } else {
      await createEntry(entry);
      if (!again) setDialog(null);
      setNotice(null);
      setToast(`Đã ghi khoản ${entry.kind === "income" ? "thu" : "chi"} ${money(entry.amount)}.`);
    }
    await reload();
  }

  return (
    <section className="expense-page" aria-busy={busy && !summary}>
      <div className="head">
        <h1>Chi tiêu</h1>
        <button type="button" className="btn primary add" aria-label="Thêm khoản" onClick={() => setDialog({ mode: "create" })}>
          <span aria-hidden="true">+</span>
          <span className="add-label"> Thêm khoản</span>
        </button>
      </div>

      <div className="tabs section-tabs">
        <button type="button" aria-current={tab === "overview" ? "page" : undefined} onClick={() => setTab("overview")}>
          Tổng quan
        </button>
        <button type="button" aria-current={tab === "categories" ? "page" : undefined} onClick={() => setTab("categories")}>
          Danh mục
        </button>
        <button type="button" aria-current={tab === "goals" ? "page" : undefined} onClick={() => setTab("goals")}>
          Mục tiêu
        </button>
      </div>

      {loadError && (
        <div className="banner" role="alert">
          <span>Không tải được dữ liệu, hãy thử lại.</span>
          <button type="button" className="btn" onClick={() => void reload()}>
            Thử lại
          </button>
        </div>
      )}
      {notice && (
        <p className="banner" role="alert">
          {notice}
        </p>
      )}

      {tab === "overview" ? (
        summary ? (
          <Dashboard
            summary={summary}
            budgets={budgets}
            categories={categories}
            entries={entries}
            faded={busy || loadError}
            onMonth={(delta) => setMonth(shiftMonth(summary.month, delta))}
            onAdd={() => setDialog({ mode: "create" })}
            onEdit={(entry) => setDialog({ mode: "edit", entry })}
            onChanged={async () => {
              setNotice(null);
              await reload();
            }}
            onGone={async () => {
              setNotice("Khoản này không còn nữa; danh sách đã được nạp lại.");
              await reload();
            }}
          />
        ) : (
          !loadError && <Skeleton />
        )
      ) : tab === "goals" ? (
        <GoalsPanel />
      ) : (
        <div className="categories">
          <CategoryForm onCreated={reload} />
          {/* The summary arrives with the categories: without it an empty list means "not loaded". */}
          {summary ? (
            <CategoryManager categories={categories} onChanged={reload} />
          ) : (
            !loadError && <div className="card skel" aria-hidden="true" />
          )}
        </div>
      )}

      {dialog && (
        <Dialog title={dialog.mode === "edit" ? "Sửa khoản" : "Thêm khoản"} onClose={() => setDialog(null)}>
          <EntryForm
            categories={categories}
            initial={dialog.mode === "edit" ? dialog.entry : undefined}
            label={dialog.mode === "edit" ? "Sửa khoản" : "Ghi khoản"}
            onSubmit={saveEntry}
            onCancel={() => setDialog(null)}
            onNeedCategory={() => {
              setDialog(null);
              setTab("categories");
            }}
          />
        </Dialog>
      )}

      {toast && (
        <div className="toast" role="status">
          {toast}
        </div>
      )}
    </section>
  );
}

function Skeleton() {
  return (
    <div className="skeleton" aria-hidden="true">
      <div className="stats">
        <div className="card skel" />
        <div className="card skel" />
        <div className="card skel" />
      </div>
      <div className="card skel tall" />
    </div>
  );
}

function Dashboard({
  summary,
  budgets,
  categories,
  entries,
  faded,
  onMonth,
  onAdd,
  onEdit,
  onChanged,
  onGone,
}: {
  summary: Summary;
  budgets: Budgets | null;
  categories: Category[];
  entries: Entry[];
  faded: boolean;
  onMonth: (delta: number) => void;
  onAdd: () => void;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const [year, mm] = summary.month.split("-");
  return (
    <div className={faded ? "dashboard faded" : "dashboard"}>
      <nav
        className="monthbar"
        aria-label="Chọn tháng"
        onKeyDown={(e) => {
          if (e.key === "ArrowLeft") onMonth(-1);
          if (e.key === "ArrowRight") onMonth(1);
        }}
      >
        <button type="button" className="btn" aria-label="Tháng trước" onClick={() => onMonth(-1)}>
          ‹
        </button>
        <h2>
          Tháng {Number(mm)}/{year}
        </h2>
        <button type="button" className="btn" aria-label="Tháng sau" onClick={() => onMonth(1)}>
          ›
        </button>
      </nav>
      {budgets && <BudgetAlerts budgets={budgets} onChanged={onChanged} onAdd={onAdd} />}
      <dl className="stats" aria-label="Tổng của tháng">
        <div className="card stat">
          <dt>Tổng thu</dt>
          <dd className="money income">{money(summary.totalIncome)}</dd>
        </div>
        <div className="card stat">
          <dt>Tổng chi</dt>
          <dd className="money expense">{money(summary.totalExpense)}</dd>
        </div>
        <div className="card stat">
          <dt>Chênh lệch</dt>
          <dd className={`money ${balanceClass(summary.balance)}`}>{signedMoney(summary.balance)}</dd>
        </div>
      </dl>
      {budgets && <BudgetCard budgets={budgets} categories={categories} onChanged={onChanged} />}
      {budgets && <IncomeGoalCard budgets={budgets} onChanged={onChanged} />}
      {(summary.expenseByCategory.length > 0 || summary.incomeByCategory.length > 0) && (
        <div className="cols">
          <CategoryTotals title="Chi theo danh mục" kind="expense" items={summary.expenseByCategory} />
          <CategoryTotals title="Thu theo danh mục" kind="income" items={summary.incomeByCategory} />
        </div>
      )}
      <EntryList entries={entries} onAdd={onAdd} onEdit={onEdit} onChanged={onChanged} onGone={onGone} />
    </div>
  );
}

function CategoryTotals({ title, kind, items }: { title: string; kind: Kind; items: CategoryTotal[] }) {
  if (items.length === 0) return null;
  // Percentages only size the bars and labels; the money itself comes from the server.
  const sum = items.reduce((n, i) => n + Number(i.total), 0);
  return (
    <div className="card">
      <h3>{title}</h3>
      <ul aria-label={title} className="cats">
        {items.map((i) => {
          const pct = sum > 0 ? Math.round((Number(i.total) / sum) * 100) : 0;
          return (
            <li key={i.categoryId}>
              <div className="row">
                <span>{i.name}</span>{" "}
                <span className="money">
                  {money(i.total)} <span className="pct">{pct}%</span>
                </span>
              </div>
              <div className="track" aria-hidden="true">
                <div className={`fill ${kind}`} style={{ width: `${pct}%` }} />
              </div>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

function CategoryForm({ onCreated }: { onCreated: () => Promise<void> }) {
  const [name, setName] = useState("");
  const [error, setError] = useState<string | null>(null);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    try {
      await createCategory(name);
      setName("");
      setError(null);
      await onCreated();
    } catch (e) {
      setError(errorOf(e).message);
    }
  }

  return (
    <form onSubmit={submit} aria-label="Tạo danh mục" className="card category-form">
      <div className="field grow">
        <label htmlFor="category-name">Tên danh mục</label>
        <input
          id="category-name"
          className="input"
          value={name}
          aria-invalid={error ? true : undefined}
          onChange={(e) => setName(e.target.value)}
        />
        {error && (
          <p role="alert" className="err">
            Tên danh mục: {error}
          </p>
        )}
      </div>
      <button type="submit" className="btn primary">
        Tạo danh mục
      </button>
    </form>
  );
}

function EntryForm({
  categories,
  initial,
  label,
  onSubmit,
  onCancel,
  onNeedCategory,
}: {
  categories: Category[];
  initial?: Entry;
  label: string;
  onSubmit: (entry: NewEntry, again: boolean) => Promise<void>;
  onCancel: () => void;
  onNeedCategory: () => void;
}) {
  const [kind, setKind] = useState<Kind>(initial?.kind ?? "expense");
  const [amount, setAmount] = useState(initial?.amount ?? "");
  const [date, setDate] = useState(initial?.date ?? "");
  const [categoryId, setCategoryId] = useState(initial?.categoryId ?? "");
  const [note, setNote] = useState(initial?.note ?? "");
  const [error, setError] = useState<{ field?: string; message: string } | null>(null);
  const [sending, setSending] = useState(false);
  const markSaved = useDialogSaved();
  // An archived category cannot be picked for new entries, but an entry already in one may keep it.
  const choices = categories.filter((c) => !c.archived || c.id === initial?.categoryId);

  async function send(keepOpen: boolean) {
    if (sending) return;
    setSending(true);
    try {
      await onSubmit({ kind, amount, date, categoryId, note }, keepOpen);
      if (keepOpen) {
        setAmount("");
        setNote("");
        markSaved();
      }
      setError(null);
    } catch (e) {
      setError(errorOf(e));
    } finally {
      setSending(false);
    }
  }

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void send(false);
  }

  const fieldError = (field: string) =>
    error?.field === field && (
      <p role="alert" className="err">
        {error.message}
      </p>
    );

  return (
    <form onSubmit={submit} aria-label={label}>
      <div className="field">
        <span className="label" id="kind-label">
          Loại
        </span>
        <div className="kind" role="group" aria-labelledby="kind-label">
          {(["expense", "income"] as Kind[]).map((k) => (
            <button key={k} type="button" aria-pressed={kind === k} onClick={() => setKind(k)}>
              {KIND_LABEL[k]}
            </button>
          ))}
        </div>
        {fieldError("kind")}
      </div>
      <div className="field">
        <label htmlFor="entry-amount">Số tiền</label>
        <input
          id="entry-amount"
          className="input money"
          inputMode="decimal"
          autoComplete="off"
          data-autofocus
          value={amount}
          aria-invalid={error?.field === "amount" ? true : undefined}
          onChange={(e) => setAmount(e.target.value)}
        />
        <AmountPreview value={amount} />
        {fieldError("amount")}
      </div>
      <div className="field">
        <label htmlFor="entry-category">Danh mục</label>
        <select
          id="entry-category"
          className="input"
          value={categoryId}
          aria-invalid={error?.field === "categoryId" ? true : undefined}
          onChange={(e) => setCategoryId(e.target.value)}
        >
          <option value="">Chọn danh mục</option>
          {choices.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
        {choices.length === 0 && (
          <p className="hint">
            Chưa có danh mục.{" "}
            <button type="button" className="link" onClick={onNeedCategory}>
              Tạo danh mục đầu tiên
            </button>
          </p>
        )}
        {fieldError("categoryId")}
      </div>
      <div className="field">
        <label htmlFor="entry-date">Ngày</label>
        <input
          id="entry-date"
          className="input"
          type="date"
          value={date}
          aria-describedby="entry-date-hint"
          onChange={(e) => setDate(e.target.value)}
        />
        <p className="hint" id="entry-date-hint">
          Để trống là hôm nay.
        </p>
        {fieldError("date")}
      </div>
      <div className="field">
        <label htmlFor="entry-note">Ghi chú</label>
        <input id="entry-note" className="input" value={note} onChange={(e) => setNote(e.target.value)} />
        {fieldError("note")}
      </div>
      {error && !error.field && (
        <p role="alert" className="err">
          {error.message}
        </p>
      )}
      <div className="foot">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Hủy
        </button>
        {!initial && (
          <button type="button" className="btn" disabled={sending} onClick={() => void send(true)}>
            Lưu và thêm tiếp
          </button>
        )}
        <button type="submit" className="btn primary" disabled={sending}>
          {initial ? "Lưu" : label}
        </button>
      </div>
    </form>
  );
}

function EntryList({
  entries,
  onAdd,
  onEdit,
  onChanged,
  onGone,
}: {
  entries: Entry[];
  onAdd: () => void;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  if (entries.length === 0) {
    return (
      <div className="card empty">
        <p>Chưa có khoản nào trong tháng này.</p>
        <button type="button" className="btn primary" onClick={onAdd}>
          Thêm khoản đầu tiên
        </button>
      </div>
    );
  }
  return (
    <div className="card">
      <h3>Các khoản trong tháng</h3>
      <ul aria-label="Các khoản trong tháng" className="entries">
        {entries.map((e) => (
          <EntryRow key={e.id} entry={e} onEdit={onEdit} onChanged={onChanged} onGone={onGone} />
        ))}
      </ul>
    </div>
  );
}

function EntryRow({
  entry: e,
  onEdit,
  onChanged,
  onGone,
}: {
  entry: Entry;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const confirm = useConfirm();
  const [error, setError] = useState<string | null>(null);

  async function remove() {
    try {
      await deleteEntry(e.id);
      await onChanged();
    } catch (err) {
      if (err instanceof FieldError && err.status === 404) await onGone();
      else setError(errorOf(err).message);
    }
  }

  const sign = e.kind === "income" ? "+" : "−";
  return (
    <li className="entry">
      <span className="date">{showDate(e.date)}</span>
      <span className={`badge ${e.kind}`}>{KIND_LABEL[e.kind]}</span>
      <span className="what">
        <span className="cat-name">{e.categoryName}</span>
        {e.note && <span className="note">{e.note}</span>}
      </span>
      <span className={`amt money ${e.kind === "income" ? "income" : "expense"}`}>
        {sign}
        {money(e.amount)}
      </span>
      <span className="acts">
        {confirm.asking ? (
          <Fragment key="ask">
            <span className="ask">Xóa khoản này? Không khôi phục được.</span>
            <button type="button" className="btn danger" onClick={remove}>
              Xác nhận xóa
            </button>
            <button type="button" className="btn ghost" autoFocus onClick={confirm.cancel}>
              Hủy xóa
            </button>
          </Fragment>
        ) : (
          <Fragment key="idle">
            <button type="button" className="btn ghost" onClick={() => onEdit(e)}>
              Sửa
            </button>
            <button type="button" className="btn ghost" autoFocus={confirm.cancelled} onClick={confirm.ask}>
              Xóa
            </button>
          </Fragment>
        )}
      </span>
      {error && (
        <p role="alert" className="err wide">
          {error}
        </p>
      )}
    </li>
  );
}
