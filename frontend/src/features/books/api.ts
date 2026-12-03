import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type BookStatus = "want" | "reading" | "done";
export type Book = {
  id: string;
  title: string;
  author: string | null;
  status: BookStatus;
  note: string | null;
  category: string | null;
  createdAt: string;
};
export type BookInput = { title: string; author: string; status: BookStatus; note: string; category: string };

export const STATUS_LABEL: Record<BookStatus, string> = { want: "Muốn đọc", reading: "Đang đọc", done: "Đã đọc" };
export const STATUSES: BookStatus[] = ["want", "reading", "done"];
export const STATUS_OPTIONS = STATUSES.map((value) => ({ value, label: STATUS_LABEL[value] }));

const url = "/api/v1/book/books";

export const listBooks = () => requestJson<Book[]>(url);
export const createBook = (book: BookInput) => requestJson<Book>(url, jsonInit("POST", book));
export const updateBook = (id: string, book: BookInput) => requestJson<Book>(`${url}/${id}`, jsonInit("PUT", book));
export const deleteBook = (id: string) => requestVoid(`${url}/${id}`, { method: "DELETE" });

/** The whole book as the update call wants it, with some fields changed. */
export const inputOf = (b: Book, patch: Partial<BookInput> = {}): BookInput => ({
  title: b.title,
  author: b.author ?? "",
  status: b.status,
  note: b.note ?? "",
  category: b.category ?? "",
  ...patch,
});
