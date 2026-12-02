import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";
import {
  type Category,
  type CategoryTotal,
  type Entry,
  FieldError,
  type Summary,
  type Kind,
  createCategory,
  createEntry,
  getSummary,
  listCategories,
  listEntries,
} from "./expenseApi";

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

export default function ExpensePage() {
  const [categories, setCategories] = useState<Category[]>([]);
  const [entries, setEntries] = useState<Entry[]>([]);
  const [summary, setSummary] = useState<Summary | null>(null);
  // undefined lets the server choose the current month (Vietnam time).
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [loadError, setLoadError] = useState(false);

  const latest = useRef(0);

  const reload = useCallback(async () => {
    const request = ++latest.current;
    try {
      const [c, e, s] = await Promise.all([listCategories(), listEntries(month), getSummary(month)]);
      if (request !== latest.current) return; // a newer month was asked for meanwhile
      setCategories(c);
      setEntries(e);
      setSummary(s);
      setLoadError(false);
    } catch {
      if (request === latest.current) setLoadError(true);
    }
  }, [month]);

  useEffect(() => {
    void reload();
  }, [reload]);

  return (
    <section>
      <h2>Chi tiêu</h2>
      {loadError && <p role="alert">Không tải được dữ liệu, hãy thử lại.</p>}
      {summary && (
        <Dashboard summary={summary} entries={entries} onMonth={(delta) => setMonth(shiftMonth(summary.month, delta))} />
      )}
      <CategoryForm onCreated={reload} />
      <EntryForm categories={categories} onCreated={reload} />
    </section>
  );
}

function Dashboard({
  summary,
  entries,
  onMonth,
}: {
  summary: Summary;
  entries: Entry[];
  onMonth: (delta: number) => void;
}) {
  const [year, mm] = summary.month.split("-");
  return (
    <div>
      <nav aria-label="Chọn tháng">
        <button type="button" onClick={() => onMonth(-1)}>
          Tháng trước
        </button>
        <h3>
          Tháng {Number(mm)}/{year}
        </h3>
        <button type="button" onClick={() => onMonth(1)}>
          Tháng sau
        </button>
      </nav>
      <dl aria-label="Tổng của tháng">
        <dt>Tổng thu</dt>
        <dd>{money(summary.totalIncome)}</dd>
        <dt>Tổng chi</dt>
        <dd>{money(summary.totalExpense)}</dd>
        <dt>Chênh lệch</dt>
        <dd>{signedMoney(summary.balance)}</dd>
      </dl>
      <CategoryTotals title="Chi theo danh mục" items={summary.expenseByCategory} />
      <CategoryTotals title="Thu theo danh mục" items={summary.incomeByCategory} />
      <EntryList entries={entries} />
    </div>
  );
}

function CategoryTotals({ title, items }: { title: string; items: CategoryTotal[] }) {
  if (items.length === 0) return null;
  return (
    <div>
      <h4>{title}</h4>
      <ul aria-label={title}>
        {items.map((i) => (
          <li key={i.categoryId}>
            {i.name} <span>{money(i.total)}</span>
          </li>
        ))}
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
    <form onSubmit={submit} aria-label="Tạo danh mục">
      <label>
        Tên danh mục
        <input value={name} onChange={(e) => setName(e.target.value)} />
      </label>
      <button type="submit">Tạo danh mục</button>
      {error && <p role="alert">Tên danh mục: {error}</p>}
    </form>
  );
}

const FIELD_LABEL: Record<string, string> = {
  kind: "Loại",
  amount: "Số tiền",
  date: "Ngày",
  categoryId: "Danh mục",
  note: "Ghi chú",
};

function EntryForm({ categories, onCreated }: { categories: Category[]; onCreated: () => Promise<void> }) {
  const [kind, setKind] = useState<Kind>("expense");
  const [amount, setAmount] = useState("");
  const [date, setDate] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<{ field?: string; message: string } | null>(null);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    try {
      await createEntry({ kind, amount, date, categoryId, note });
      setAmount("");
      setNote("");
      setError(null);
      await onCreated();
    } catch (e) {
      setError(errorOf(e));
    }
  }

  return (
    <form onSubmit={submit} aria-label="Ghi khoản">
      <label>
        Loại
        <select value={kind} onChange={(e) => setKind(e.target.value as Kind)}>
          <option value="expense">Chi</option>
          <option value="income">Thu</option>
        </select>
      </label>
      <label>
        Số tiền
        <input inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
      </label>
      <label>
        Ngày (để trống là hôm nay)
        <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
      </label>
      <label>
        Danh mục
        <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
          <option value="">Chọn danh mục</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </label>
      <label>
        Ghi chú
        <input value={note} onChange={(e) => setNote(e.target.value)} />
      </label>
      <button type="submit">Ghi khoản</button>
      {error && (
        <p role="alert">
          {error.field ? `${FIELD_LABEL[error.field] ?? error.field}: ` : ""}
          {error.message}
        </p>
      )}
    </form>
  );
}

function EntryList({ entries }: { entries: Entry[] }) {
  if (entries.length === 0) return <p>Chưa có khoản nào trong tháng này.</p>;
  return (
    <ul aria-label="Các khoản trong tháng">
      {entries.map((e) => (
        <li key={e.id}>
          <span>{e.date}</span> <strong>{KIND_LABEL[e.kind]}</strong> <span>{vnd.format(Number(e.amount))} ₫</span>{" "}
          <span>{e.categoryName}</span>
          {e.note && <em> {e.note}</em>}
        </li>
      ))}
    </ul>
  );
}
