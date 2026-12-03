import { useState } from "react";
import { useResource } from "../../shared/hooks/useResource";
import { Card, Dialog, EmptyState, ErrorBanner, NavTabs, PageHeader, SelectField, Skeleton, TextField } from "../../shared/ui";
import { type BookStatus, createBook, listBooks, STATUS_LABEL, STATUSES } from "./api";
import { BookForm } from "./components/BookForm";
import { BookRow } from "./components/BookRow";
import { ANY, categoryFilter, keyOf } from "./categoryFilter";
import "./books.css";

type Filter = "all" | BookStatus;

export function BooksPage() {
  const { data: books, loadError, reload, loading } = useResource(listBooks);
  const [filter, setFilter] = useState<Filter>("all");
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState(ANY);
  const [adding, setAdding] = useState(false);
  const add = () => setAdding(true);

  const needle = query.trim().toLowerCase();
  const { categories, options, offers } = categoryFilter(books ?? []);
  // The filtered category can vanish with its last book; fall back instead of showing an empty list.
  if (books !== null && !offers(category)) setCategory(ANY);
  const shown = (books ?? []).filter(
    (b) =>
      (filter === "all" || b.status === filter) &&
      (category === ANY || keyOf(b.category) === category) &&
      (needle === "" || b.title.toLowerCase().includes(needle)),
  );
  const count = (f: Filter) => (books ?? []).filter((b) => f === "all" || b.status === f).length;
  const filters = (["all", ...STATUSES] as Filter[]).map((f) => ({
    value: f,
    label: `${f === "all" ? "Tất cả" : STATUS_LABEL[f]} (${count(f)})`,
  }));

  return (
    <section className="books" aria-busy={loading}>
      <PageHeader title="Sách" action={{ label: "Thêm sách", onClick: add }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách sách, hãy thử lại.</ErrorBanner>}
      <NavTabs label="Lọc theo trạng thái" options={filters} value={filter} onChange={setFilter} />
      <div className="book-filters">
        <TextField label="Tìm theo tên" type="search" value={query} onValueChange={setQuery} />
        {categories.length > 0 && <SelectField label="Lọc theo loại" options={options} value={category} onValueChange={setCategory} />}
      </div>

      {books === null ? (
        !loadError && <Skeleton />
      ) : shown.length === 0 ? (
        <EmptyState
          message={books.length === 0 ? "Chưa có sách nào. Thêm cuốn đầu tiên bạn muốn đọc." : "Không có sách nào khớp."}
          action={books.length === 0 ? { label: "Thêm sách", onClick: add } : undefined}
        />
      ) : (
        <Card>
          <ul aria-label="Danh sách sách" className="booklist">
            {shown.map((b) => (
              <BookRow key={b.id} book={b} categories={categories} onChanged={reload} />
            ))}
          </ul>
        </Card>
      )}

      {adding && (
        <Dialog title="Thêm sách" onClose={() => setAdding(false)}>
          <BookForm
            categories={categories}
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
