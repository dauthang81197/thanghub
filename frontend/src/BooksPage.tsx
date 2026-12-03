import { type FormEvent, useCallback, useEffect, useState } from "react";
import {
  type Book,
  type BookInput,
  type BookStatus,
  STATUSES,
  STATUS_LABEL,
  createBook,
  deleteBook,
  listBooks,
  updateBook,
} from "./bookApi";
import Dialog from "./Dialog";
import { FieldError } from "./expenseApi";

type Filter = "all" | BookStatus;

const inputOf = (b: Book, patch: Partial<BookInput> = {}): BookInput => ({
  title: b.title,
  author: b.author ?? "",
  status: b.status,
  note: b.note ?? "",
  ...patch,
});

const messageOf = (e: unknown) => (e instanceof FieldError ? e.message : "Có lỗi xảy ra, hãy thử lại.");

export default function BooksPage() {
  const [books, setBooks] = useState<Book[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [filter, setFilter] = useState<Filter>("all");
  const [query, setQuery] = useState("");
  const [adding, setAdding] = useState(false);

  const reload = useCallback(async () => {
    try {
      setBooks(await listBooks());
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  const needle = query.trim().toLowerCase();
  const shown = (books ?? []).filter(
    (b) => (filter === "all" || b.status === filter) && (needle === "" || b.title.toLowerCase().includes(needle)),
  );
  const count = (s: Filter) => (books ?? []).filter((b) => s === "all" || b.status === s).length;

  return (
    <section className="books" aria-busy={books === null && !loadError}>
      <div className="head">
        <h1>Sách</h1>
        <button type="button" className="btn primary add" aria-label="Thêm sách" onClick={() => setAdding(true)}>
          <span aria-hidden="true">+</span>
          <span className="add-label"> Thêm sách</span>
        </button>
      </div>

      {loadError && (
        <div className="banner" role="alert">
          <span>Không tải được danh sách sách, hãy thử lại.</span>
          <button type="button" className="btn" onClick={() => void reload()}>
            Thử lại
          </button>
        </div>
      )}

      <div className="tabs filters" role="group" aria-label="Lọc theo trạng thái">
        {(["all", ...STATUSES] as Filter[]).map((f) => (
          <button key={f} type="button" aria-current={filter === f ? "page" : undefined} onClick={() => setFilter(f)}>
            {f === "all" ? "Tất cả" : STATUS_LABEL[f]} ({count(f)})
          </button>
        ))}
      </div>
      <div className="field">
        <label htmlFor="book-search">Tìm theo tên</label>
        <input id="book-search" className="input" type="search" value={query} onChange={(e) => setQuery(e.target.value)} />
      </div>

      {books === null ? (
        !loadError && <div className="card skel" />
      ) : shown.length === 0 ? (
        <div className="card empty">
          <p>{books.length === 0 ? "Chưa có sách nào. Thêm cuốn đầu tiên bạn muốn đọc." : "Không có sách nào khớp."}</p>
          {books.length === 0 && (
            <button type="button" className="btn primary" onClick={() => setAdding(true)}>
              Thêm sách
            </button>
          )}
        </div>
      ) : (
        <div className="card">
          <ul aria-label="Danh sách sách" className="booklist">
            {shown.map((b) => (
              <BookRow key={b.id} book={b} onChanged={reload} />
            ))}
          </ul>
        </div>
      )}

      {adding && (
        <Dialog title="Thêm sách" onClose={() => setAdding(false)}>
          <BookForm
            label="Thêm sách"
            submitLabel="Lưu sách"
            onCancel={() => setAdding(false)}
            onSubmit={async (input) => {
              await createBook(input);
              setAdding(false);
              await reload();
            }}
          />
        </Dialog>
      )}
    </section>
  );
}

function BookForm({
  label,
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  label: string;
  submitLabel: string;
  initial?: Book;
  onSubmit: (input: BookInput) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [author, setAuthor] = useState(initial?.author ?? "");
  const [status, setStatus] = useState<BookStatus>(initial?.status ?? "want");
  const [error, setError] = useState<FieldError | null>(null);
  const [sending, setSending] = useState(false);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    if (sending) return;
    setSending(true);
    try {
      await onSubmit({ title, author, status, note: initial?.note ?? "" });
    } catch (e) {
      setError(e instanceof FieldError ? e : new FieldError(undefined, messageOf(e)));
      setSending(false);
    }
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
        <label htmlFor={`${label}-title`}>Tên sách</label>
        <input
          id={`${label}-title`}
          className="input"
          value={title}
          data-autofocus
          aria-invalid={error?.field === "title" || undefined}
          onChange={(e) => setTitle(e.target.value)}
        />
        {fieldError("title")}
      </div>
      <div className="field">
        <label htmlFor={`${label}-author`}>Tác giả (không bắt buộc)</label>
        <input
          id={`${label}-author`}
          className="input"
          value={author}
          aria-invalid={error?.field === "author" || undefined}
          onChange={(e) => setAuthor(e.target.value)}
        />
        {fieldError("author")}
      </div>
      <div className="field">
        <label htmlFor={`${label}-status`}>Trạng thái</label>
        <select id={`${label}-status`} className="input" value={status} onChange={(e) => setStatus(e.target.value as BookStatus)}>
          {STATUSES.map((s) => (
            <option key={s} value={s}>
              {STATUS_LABEL[s]}
            </option>
          ))}
        </select>
        {fieldError("status")}
      </div>
      {error && !error.field && (
        <p role="alert" className="err">
          {error.message}
        </p>
      )}
      <div className="form-actions">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Hủy
        </button>
        <button type="submit" className="btn primary" disabled={sending}>
          {submitLabel}
        </button>
      </div>
    </form>
  );
}

function BookRow({ book, onChanged }: { book: Book; onChanged: () => Promise<void> }) {
  const [mode, setMode] = useState<"view" | "edit" | "note" | "delete">("view");
  const [note, setNote] = useState(book.note ?? "");
  const [error, setError] = useState<string | null>(null);

  async function run(action: () => Promise<unknown>, after?: () => void) {
    try {
      await action();
      setError(null);
      after?.();
    } catch (e) {
      setError(messageOf(e));
      // The book may be gone already (404); reload so the list shows the truth.
      if (e instanceof FieldError && e.status === 404) after?.();
    }
    await onChanged();
  }

  return (
    <li className="bookrow">
      <div className="book-main">
        <strong className="book-title">{book.title}</strong>
        {book.author && <span className="book-author">{book.author}</span>}
        {book.note && mode !== "note" && <p className="book-note">{book.note}</p>}
      </div>
      <select
        className="input status"
        aria-label={`Trạng thái của ${book.title}`}
        value={book.status}
        onChange={(e) => void run(() => updateBook(book.id, inputOf(book, { status: e.target.value as BookStatus })))}
      >
        {STATUSES.map((s) => (
          <option key={s} value={s}>
            {STATUS_LABEL[s]}
          </option>
        ))}
      </select>
      <span className="acts shown">
        {mode === "delete" ? (
          <>
            <span className="ask">Xóa sách này? Không khôi phục được.</span>
            <button
              type="button"
              className="btn danger"
              aria-label={`Xác nhận xóa ${book.title}`}
              onClick={() => void run(() => deleteBook(book.id), () => setMode("view"))}
            >
              Xóa
            </button>
            <button type="button" className="btn ghost" onClick={() => setMode("view")}>
              Hủy
            </button>
          </>
        ) : (
          <>
            <button
              type="button"
              className="btn ghost"
              aria-label={`Ghi chú ${book.title}`}
              onClick={() => {
                setNote(book.note ?? "");
                setMode(mode === "note" ? "view" : "note");
              }}
            >
              Ghi chú
            </button>
            <button type="button" className="btn ghost" aria-label={`Sửa ${book.title}`} onClick={() => setMode("edit")}>
              Sửa
            </button>
            <button type="button" className="btn ghost" aria-label={`Xóa ${book.title}`} onClick={() => setMode("delete")}>
              Xóa
            </button>
          </>
        )}
      </span>
      {mode === "note" && (
        <form
          className="wide book-noteform"
          aria-label={`Ghi chú cho ${book.title}`}
          onSubmit={(ev) => {
            ev.preventDefault();
            void run(() => updateBook(book.id, inputOf(book, { note })), () => setMode("view"));
          }}
        >
          <textarea
            className="input"
            rows={4}
            aria-label={`Nội dung ghi chú của ${book.title}`}
            value={note}
            autoFocus
            onChange={(e) => setNote(e.target.value)}
          />
          <div className="form-actions">
            <button type="button" className="btn ghost" onClick={() => setMode("view")}>
              Hủy
            </button>
            <button type="submit" className="btn primary">
              Lưu ghi chú
            </button>
          </div>
        </form>
      )}
      {mode === "edit" && (
        <Dialog title="Sửa sách" onClose={() => setMode("view")}>
          <BookForm
            label="Sửa sách"
            submitLabel="Lưu thay đổi"
            initial={book}
            onCancel={() => setMode("view")}
            onSubmit={async (input) => {
              await updateBook(book.id, { ...input, note: book.note ?? "" });
              setMode("view");
              await onChanged();
            }}
          />
        </Dialog>
      )}
      {error && (
        <p role="alert" className="err wide">
          Sách: {error}
        </p>
      )}
    </li>
  );
}
