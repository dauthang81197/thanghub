import { useRef, useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Card, Dialog, EmptyState, ErrorBanner, NavTabs, PageHeader, SelectField, Skeleton, TextField } from "../../shared/ui";
import { type BookStatus, createBook, listBooks, STATUS_LABEL, STATUSES } from "./api";
import { BookForm } from "./components/BookForm";
import { BookReader } from "./components/BookReader";
import { BookRow } from "./components/BookRow";
import { ImportPdf } from "./components/ImportPdf";
import { ANY, categoryFilter, keyOf } from "./categoryFilter";
import "./books.css";

type Filter = "all" | BookStatus;

/** `dataVersion` goes up when data was changed from outside the page. */
export function BooksPage({ dataVersion = 0 }: { dataVersion?: number } = {}) {
  const { data: books, loadError, reload, loading } = useResource(listBooks);
  // The filters and an open book stay.
  useOnBump(dataVersion, () => void reload());
  const [filter, setFilter] = useState<Filter>("all");
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState(ANY);
  const [adding, setAdding] = useState(false);
  const [readingId, setReadingId] = useState<string>();
  const pageSaved = useRef(Promise.resolve());

  // The list may be old: wait for our own page to be saved and ask again, so the book opens where it was left.
  async function read(id: string) {
    await pageSaved.current;
    await reload();
    setReadingId(id);
  }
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

  // A book that has gone, or lost its file, closes the reader by itself.
  const reading = books?.find((b) => b.id === readingId && b.fileName);
  // The list stays mounted behind the reader, so an upload under way keeps its progress and its error.
  return (
    <>
      {reading && (
        <BookReader
          key={reading.id}
          book={reading}
          onClose={(saved) => {
            setReadingId(undefined);
            pageSaved.current = saved;
            void saved.then(reload);
          }}
        />
      )}
      <div hidden={!!reading}>
        <section className="books" aria-busy={loading}>
          <PageHeader title="Sách" action={{ label: "Thêm sách", onClick: add }} />
          <ImportPdf
            onImported={async () => {
              // The new book must not be hidden by what was being filtered.
              setFilter("all");
              setQuery("");
              setCategory(ANY);
              await reload();
            }}
          />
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
                  <BookRow key={b.id} book={b} categories={categories} onChanged={reload} onRead={() => void read(b.id)} />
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
      </div>
    </>
  );
}
