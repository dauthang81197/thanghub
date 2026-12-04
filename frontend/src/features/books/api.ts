import { apiFetch, FieldError, jsonInit, requestJson, requestVoid } from "../../shared/api";

export type BookStatus = "want" | "reading" | "done";
export type Book = {
  id: string;
  title: string;
  author: string | null;
  status: BookStatus;
  note: string | null;
  category: string | null;
  createdAt: string;
  /** The attached PDF; null when the book has none. */
  fileName: string | null;
  fileSize: number | null;
  lastPage: number | null;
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

export const MAX_PDF_BYTES = 50 * 1024 * 1024;

/** Why this file cannot be sent, if it cannot. The server checks again. */
export function pdfProblem(file: File) {
  if (file.type !== "application/pdf" && !file.name.toLowerCase().endsWith(".pdf")) return "Chỉ nhận file PDF.";
  if (file.size > MAX_PDF_BYTES) return "File tối đa 50 MB.";
  return undefined;
}

const upload = (method: string, file: File): RequestInit => {
  const body = new FormData();
  body.append("file", file);
  return { method, body };
};

export const importPdf = (file: File) => requestJson<Book>(`${url}/import`, upload("POST", file));
export const attachPdf = (id: string, file: File) => requestJson<Book>(`${url}/${id}/file`, upload("PUT", file));
export const savePage = (id: string, page: number) => requestVoid(`${url}/${id}/page`, jsonInit("PUT", { page }));

/** The file needs the access token, so it is fetched here and handed to the reader as bytes. */
export async function fetchPdf(id: string) {
  const res = await apiFetch(`${url}/${id}/file`);
  if (!res.ok) {
    const body = (await res.json().catch(() => ({}))) as { detail?: string };
    throw new FieldError(undefined, body.detail ?? `Không tải được file (${res.status})`, res.status);
  }
  return res.arrayBuffer();
}

/** The whole book as the update call wants it, with some fields changed. */
export const inputOf = (b: Book, patch: Partial<BookInput> = {}): BookInput => ({
  title: b.title,
  author: b.author ?? "",
  status: b.status,
  note: b.note ?? "",
  category: b.category ?? "",
  ...patch,
});
