import { type FormEvent, useCallback, useEffect, useState } from "react";
import {
  type Category,
  type Entry,
  FieldError,
  type Kind,
  createCategory,
  createEntry,
  listCategories,
  listEntries,
} from "./expenseApi";

const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
const KIND_LABEL: Record<Kind, string> = { expense: "Chi", income: "Thu" };

function errorOf(e: unknown): { field?: string; message: string } {
  return e instanceof FieldError ? { field: e.field, message: e.message } : { message: "Có lỗi xảy ra, hãy thử lại." };
}

export default function ExpensePage() {
  const [categories, setCategories] = useState<Category[]>([]);
  const [entries, setEntries] = useState<Entry[]>([]);
  const [loadError, setLoadError] = useState(false);

  const reload = useCallback(async () => {
    try {
      const [c, e] = await Promise.all([listCategories(), listEntries()]);
      setCategories(c);
      setEntries(e);
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  return (
    <section>
      <h2>Chi tiêu tháng này</h2>
      {loadError && <p role="alert">Không tải được dữ liệu, hãy thử lại.</p>}
      <CategoryForm onCreated={reload} />
      <EntryForm categories={categories} onCreated={reload} />
      <EntryList entries={entries} />
    </section>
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
