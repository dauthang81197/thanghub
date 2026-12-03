import { apiFetch } from "./api";
import { FieldError } from "./expenseApi";

export type BookStatus = "want" | "reading" | "done";
export type Book = {
  id: string;
  title: string;
  author: string | null;
  status: BookStatus;
  note: string | null;
  createdAt: string;
};
export type BookInput = { title: string; author: string; status: BookStatus; note: string };

export const STATUS_LABEL: Record<BookStatus, string> = { want: "Muốn đọc", reading: "Đang đọc", done: "Đã đọc" };
export const STATUSES: BookStatus[] = ["want", "reading", "done"];

async function fail(res: Response): Promise<never> {
  let body: { detail?: string; field?: string } = {};
  try {
    body = await res.json();
  } catch {
    // not a problem document
  }
  throw new FieldError(body.field, body.detail ?? `Yêu cầu không thành công (${res.status})`, res.status);
}

const jsonInit = (method: string, body: unknown): RequestInit => ({
  method,
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(body),
});

export async function listBooks(): Promise<Book[]> {
  const res = await apiFetch("/api/v1/book/books");
  return res.ok ? ((await res.json()) as Book[]) : fail(res);
}

export async function createBook(book: BookInput): Promise<Book> {
  const res = await apiFetch("/api/v1/book/books", jsonInit("POST", book));
  return res.ok ? ((await res.json()) as Book) : fail(res);
}

export async function updateBook(id: string, book: BookInput): Promise<Book> {
  const res = await apiFetch(`/api/v1/book/books/${id}`, jsonInit("PUT", book));
  return res.ok ? ((await res.json()) as Book) : fail(res);
}

export async function deleteBook(id: string): Promise<void> {
  const res = await apiFetch(`/api/v1/book/books/${id}`, { method: "DELETE" });
  if (!res.ok) await fail(res);
}
