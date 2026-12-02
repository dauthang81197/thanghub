import { apiFetch } from "./api";

export type Category = { id: string; name: string };
export type Kind = "expense" | "income";
export type Entry = {
  id: string;
  kind: Kind;
  amount: string;
  currency: string;
  date: string;
  categoryId: string;
  categoryName: string;
  note: string | null;
};
export type NewEntry = { kind: Kind; amount: string; date: string; categoryId: string; note: string };

/** An API error that names the input field at fault (RFC 9457 plus a `field` member). */
export class FieldError extends Error {
  constructor(public field: string | undefined, message: string) {
    super(message);
  }
}

async function fail(res: Response): Promise<never> {
  let body: { detail?: string; field?: string } = {};
  try {
    body = await res.json();
  } catch {
    // not a problem document
  }
  throw new FieldError(body.field, body.detail ?? `Yêu cầu không thành công (${res.status})`);
}

const jsonInit = (method: string, body: unknown): RequestInit => ({
  method,
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(body),
});

export async function listCategories(): Promise<Category[]> {
  const res = await apiFetch("/api/v1/categories");
  return res.ok ? ((await res.json()) as Category[]) : fail(res);
}

export async function createCategory(name: string): Promise<Category> {
  const res = await apiFetch("/api/v1/categories", jsonInit("POST", { name }));
  return res.ok ? ((await res.json()) as Category) : fail(res);
}

const monthQuery = (month?: string) => (month ? `?month=${encodeURIComponent(month)}` : "");

/** Entries of a month ("YYYY-MM"); without one the server picks the current month. */
export async function listEntries(month?: string): Promise<Entry[]> {
  const res = await apiFetch(`/api/v1/expense/entries${monthQuery(month)}`);
  return res.ok ? ((await res.json()) as Entry[]) : fail(res);
}

export type CategoryTotal = { categoryId: string; name: string; total: string };
export type Summary = {
  month: string;
  totalIncome: string;
  totalExpense: string;
  balance: string;
  expenseByCategory: CategoryTotal[];
  incomeByCategory: CategoryTotal[];
};

export async function getSummary(month?: string): Promise<Summary> {
  const res = await apiFetch(`/api/v1/expense/summary${monthQuery(month)}`);
  return res.ok ? ((await res.json()) as Summary) : fail(res);
}

export async function createEntry(entry: NewEntry): Promise<Entry> {
  const body = { ...entry, date: entry.date || undefined };
  const res = await apiFetch("/api/v1/expense/entries", jsonInit("POST", body));
  return res.ok ? ((await res.json()) as Entry) : fail(res);
}
