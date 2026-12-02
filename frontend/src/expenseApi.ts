import { apiFetch } from "./api";

export type Category = { id: string; name: string; archived: boolean };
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
  constructor(
    public field: string | undefined,
    message: string,
    public status?: number,
  ) {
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
  throw new FieldError(body.field, body.detail ?? `Yêu cầu không thành công (${res.status})`, res.status);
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

export async function updateEntry(id: string, entry: NewEntry): Promise<Entry> {
  const body = { ...entry, date: entry.date || undefined };
  const res = await apiFetch(`/api/v1/expense/entries/${id}`, jsonInit("PUT", body));
  return res.ok ? ((await res.json()) as Entry) : fail(res);
}

export async function deleteEntry(id: string): Promise<void> {
  const res = await apiFetch(`/api/v1/expense/entries/${id}`, { method: "DELETE" });
  if (!res.ok) await fail(res);
}

export async function renameCategory(id: string, name: string): Promise<Category> {
  const res = await apiFetch(`/api/v1/categories/${id}`, jsonInit("PATCH", { name }));
  return res.ok ? ((await res.json()) as Category) : fail(res);
}

export async function setCategoryArchived(id: string, archived: boolean): Promise<Category> {
  const res = await apiFetch(`/api/v1/categories/${id}/${archived ? "archive" : "unarchive"}`, { method: "POST" });
  return res.ok ? ((await res.json()) as Category) : fail(res);
}

export type BudgetUsage = {
  categoryId: string | null;
  name: string;
  archived: boolean;
  amount: string;
  spent: string;
  remaining: string;
  percent: number;
};
export type BudgetAlert = {
  scope: string;
  level: "near" | "over" | "unusual";
  categoryId: string | null;
  name: string;
  amount: string;
  spent: string;
  percent: number;
};
export type Forecast = { amount: string; overBudget: string | null };
export type Budgets = {
  month: string;
  total: BudgetUsage | null;
  categories: BudgetUsage[];
  alerts: BudgetAlert[];
  /** Month-end spending at the pace so far; null early in the month or for other months. */
  forecast?: Forecast | null;
  /** Days since something was last recorded, once it is 2 or more; null otherwise. */
  reminder?: { days: number } | null;
  /** Wanted income for the month and how much has come in. */
  income?: IncomeGoal | null;
};

export async function getBudgets(month?: string): Promise<Budgets> {
  const res = await apiFetch(`/api/v1/expense/budgets${monthQuery(month)}`);
  return res.ok ? ((await res.json()) as Budgets) : fail(res);
}

async function noContent(res: Response): Promise<void> {
  if (!res.ok) await fail(res);
}

const budgetUrl = (scope: string, month: string) => `/api/v1/expense/budgets/${scope}?month=${encodeURIComponent(month)}`;

/** Budget "from this month on"; `categoryId` null is the whole month. */
export async function setBudget(month: string, categoryId: string | null, amount: string): Promise<void> {
  const scope = categoryId ? `categories/${categoryId}` : "total";
  await noContent(await apiFetch(budgetUrl(scope, month), jsonInit("PUT", { amount })));
}

export async function clearBudget(month: string, categoryId: string | null): Promise<void> {
  const scope = categoryId ? `categories/${categoryId}` : "total";
  await noContent(await apiFetch(budgetUrl(scope, month), { method: "DELETE" }));
}

export async function dismissAlert(month: string, scope: string, level: BudgetAlert["level"]): Promise<void> {
  await noContent(await apiFetch("/api/v1/expense/alerts/dismiss", jsonInit("POST", { month, scope, level })));
}

export type IncomeGoal = { amount: string; earned: string; remaining: string; percent: number };

export async function setIncomeGoal(month: string, amount: string): Promise<void> {
  await noContent(await apiFetch(budgetUrl("income", month), jsonInit("PUT", { amount })));
}

export async function clearIncomeGoal(month: string): Promise<void> {
  await noContent(await apiFetch(budgetUrl("income", month), { method: "DELETE" }));
}

export type Deposit = { id: string; amount: string; createdAt: string };
export type Goal = {
  id: string;
  name: string;
  target: string;
  deadline: string | null;
  saved: string;
  remaining: string;
  percent: number;
  completed: boolean;
  deposits: Deposit[];
};
export type GoalDraft = { name: string; target: string; deadline: string };

const goalsUrl = "/api/v1/expense/goals";
const goalBody = (g: GoalDraft) => ({ name: g.name, target: g.target, deadline: g.deadline || undefined });

export async function listGoals(): Promise<Goal[]> {
  const res = await apiFetch(goalsUrl);
  return res.ok ? ((await res.json()) as Goal[]) : fail(res);
}

export async function createGoal(draft: GoalDraft): Promise<Goal> {
  const res = await apiFetch(goalsUrl, jsonInit("POST", goalBody(draft)));
  return res.ok ? ((await res.json()) as Goal) : fail(res);
}

export async function updateGoal(id: string, draft: GoalDraft): Promise<Goal> {
  const res = await apiFetch(`${goalsUrl}/${id}`, jsonInit("PUT", goalBody(draft)));
  return res.ok ? ((await res.json()) as Goal) : fail(res);
}

export async function deleteGoal(id: string): Promise<void> {
  await noContent(await apiFetch(`${goalsUrl}/${id}`, { method: "DELETE" }));
}

export async function addDeposit(goalId: string, amount: string): Promise<Goal> {
  const res = await apiFetch(`${goalsUrl}/${goalId}/deposits`, jsonInit("POST", { amount }));
  return res.ok ? ((await res.json()) as Goal) : fail(res);
}

export async function updateDeposit(goalId: string, depositId: string, amount: string): Promise<Goal> {
  const res = await apiFetch(`${goalsUrl}/${goalId}/deposits/${depositId}`, jsonInit("PUT", { amount }));
  return res.ok ? ((await res.json()) as Goal) : fail(res);
}

export async function deleteDeposit(goalId: string, depositId: string): Promise<Goal> {
  const res = await apiFetch(`${goalsUrl}/${goalId}/deposits/${depositId}`, { method: "DELETE" });
  return res.ok ? ((await res.json()) as Goal) : fail(res);
}
