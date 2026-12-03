import type { Book } from "./api";

// Filter values; a real category is prefixed so no typed name can collide with these two.
export const ANY = "any";
const NONE = "none";
// Case-insensitive like the server, so recapitalising the filtered category keeps the filter.
export const keyOf = (category: string | null) => (category ? `c:${category.toLowerCase()}` : NONE);

/** The categories in use, derived from the books themselves, and what the filter can offer. */
export function categoryFilter(books: Book[]) {
  const categories = [...new Set(books.flatMap((b) => (b.category ? [b.category] : [])))].sort((a, b) => a.localeCompare(b, "vi"));
  const options = [
    { value: ANY, label: "Mọi loại" },
    ...categories.map((c) => ({ value: keyOf(c), label: c })),
    ...(books.some((b) => !b.category) ? [{ value: NONE, label: "Chưa phân loại" }] : []),
  ];
  // With no category at all there is nothing to filter by, so only "any" stays valid.
  const offers = (value: string) => value === ANY || (categories.length > 0 && options.some((o) => o.value === value));
  return { categories, options, offers };
}
