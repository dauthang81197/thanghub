import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";
import CategoryManager from "./CategoryManager";
import {
  type Category,
  type CategoryTotal,
  type Entry,
  FieldError,
  type Summary,
  type Kind,
  createCategory,
  createEntry,
  deleteEntry,
  getSummary,
  listCategories,
  listEntries,
  type NewEntry,
  updateEntry,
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
  const [notice, setNotice] = useState<string | null>(null);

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
      {notice && <p role="alert">{notice}</p>}
      {summary && (
        <Dashboard
          summary={summary}
          entries={entries}
          categories={categories}
          onMonth={(delta) => setMonth(shiftMonth(summary.month, delta))}
          onChanged={async () => {
            setNotice(null);
            await reload();
          }}
          onGone={async () => {
            setNotice("Khoản này không còn nữa; danh sách đã được nạp lại.");
            await reload();
          }}
        />
      )}
      <CategoryForm onCreated={reload} />
      <CategoryManager categories={categories} onChanged={reload} />
      <EntryForm
        categories={categories}
        label="Ghi khoản"
        onSubmit={async (entry) => {
          await createEntry(entry);
          await reload();
        }}
      />
    </section>
  );
}

function Dashboard({
  summary,
  entries,
  categories,
  onMonth,
  onChanged,
  onGone,
}: {
  summary: Summary;
  entries: Entry[];
  categories: Category[];
  onMonth: (delta: number) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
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
      <EntryList entries={entries} categories={categories} onChanged={onChanged} onGone={onGone} />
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

function EntryForm({
  categories,
  initial,
  label,
  onSubmit,
  onCancel,
}: {
  categories: Category[];
  initial?: Entry;
  label: string;
  onSubmit: (entry: NewEntry) => Promise<void>;
  onCancel?: () => void;
}) {
  const [kind, setKind] = useState<Kind>(initial?.kind ?? "expense");
  const [amount, setAmount] = useState(initial?.amount ?? "");
  const [date, setDate] = useState(initial?.date ?? "");
  const [categoryId, setCategoryId] = useState(initial?.categoryId ?? "");
  const [note, setNote] = useState(initial?.note ?? "");
  const [error, setError] = useState<{ field?: string; message: string } | null>(null);
  // An archived category cannot be picked for new entries, but an entry already in one may keep it.
  const choices = categories.filter((c) => !c.archived || c.id === initial?.categoryId);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    try {
      await onSubmit({ kind, amount, date, categoryId, note });
      if (!initial) {
        setAmount("");
        setNote("");
      }
      setError(null);
    } catch (e) {
      setError(errorOf(e));
    }
  }

  return (
    <form onSubmit={submit} aria-label={label}>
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
          {choices.map((c) => (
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
      <button type="submit">{initial ? "Lưu" : label}</button>
      {onCancel && (
        <button type="button" onClick={onCancel}>
          Hủy
        </button>
      )}
      {error && (
        <p role="alert">
          {error.field ? `${FIELD_LABEL[error.field] ?? error.field}: ` : ""}
          {error.message}
        </p>
      )}
    </form>
  );
}

function EntryList({
  entries,
  categories,
  onChanged,
  onGone,
}: {
  entries: Entry[];
  categories: Category[];
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  if (entries.length === 0) return <p>Chưa có khoản nào trong tháng này.</p>;
  return (
    <ul aria-label="Các khoản trong tháng">
      {entries.map((e) => (
        <EntryRow key={e.id} entry={e} categories={categories} onChanged={onChanged} onGone={onGone} />
      ))}
    </ul>
  );
}

function EntryRow({
  entry: e,
  categories,
  onChanged,
  onGone,
}: {
  entry: Entry;
  categories: Category[];
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const [mode, setMode] = useState<"view" | "edit" | "confirm-delete">("view");
  const [error, setError] = useState<string | null>(null);

  const isGone = (err: unknown) => err instanceof FieldError && err.status === 404;

  async function remove() {
    try {
      await deleteEntry(e.id);
      await onChanged();
    } catch (err) {
      if (isGone(err)) await onGone();
      else setError(errorOf(err).message);
    }
  }

  if (mode === "edit") {
    return (
      <li>
        <EntryForm
          categories={categories}
          initial={e}
          label="Sửa khoản"
          onCancel={() => setMode("view")}
          onSubmit={async (entry) => {
            try {
              await updateEntry(e.id, entry);
            } catch (err) {
              if (isGone(err)) {
                await onGone();
                return;
              }
              throw err;
            }
            setMode("view");
            await onChanged();
          }}
        />
      </li>
    );
  }

  return (
    <li>
      <span>{e.date}</span> <strong>{KIND_LABEL[e.kind]}</strong> <span>{vnd.format(Number(e.amount))} ₫</span>{" "}
      <span>{e.categoryName}</span>
      {e.note && <em> {e.note}</em>}{" "}
      {mode === "confirm-delete" ? (
        <>
          <span>Xóa khoản này?</span>
          <button type="button" onClick={remove}>
            Xác nhận xóa
          </button>
          <button type="button" onClick={() => setMode("view")}>
            Hủy xóa
          </button>
        </>
      ) : (
        <>
          <button type="button" onClick={() => setMode("edit")}>
            Sửa
          </button>
          <button type="button" onClick={() => setMode("confirm-delete")}>
            Xóa
          </button>
        </>
      )}
      {error && <p role="alert">{error}</p>}
    </li>
  );
}
