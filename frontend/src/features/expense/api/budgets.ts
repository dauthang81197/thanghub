import { jsonInit, requestJson, requestVoid } from "../../../shared/api";
import { monthQuery } from "./month";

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
  /** The last three come from the savings plan. */
  level: "near" | "over" | "unusual" | "daymax" | "dayusual" | "pace";
  categoryId: string | null;
  name: string;
  amount: string;
  spent: string;
  percent: number;
};
export type Forecast = { amount: string; overBudget: string | null };
export type IncomeGoal = { amount: string; earned: string; remaining: string; percent: number };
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

const budgetUrl = (scope: string, month: string) => `/api/v1/expense/budgets/${scope}${monthQuery(month)}`;
const scopeOf = (categoryId: string | null) => (categoryId ? `categories/${categoryId}` : "total");

export const getBudgets = (month?: string) => requestJson<Budgets>(`/api/v1/expense/budgets${monthQuery(month)}`);

/** Budget "from this month on"; `categoryId` null is the whole month. */
export const setBudget = (month: string, categoryId: string | null, amount: string) =>
  requestVoid(budgetUrl(scopeOf(categoryId), month), jsonInit("PUT", { amount }));
export const clearBudget = (month: string, categoryId: string | null) =>
  requestVoid(budgetUrl(scopeOf(categoryId), month), { method: "DELETE" });

export const dismissAlert = (month: string, scope: string, level: BudgetAlert["level"]) =>
  requestVoid("/api/v1/expense/alerts/dismiss", jsonInit("POST", { month, scope, level }));

export const setIncomeGoal = (month: string, amount: string) => requestVoid(budgetUrl("income", month), jsonInit("PUT", { amount }));
export const clearIncomeGoal = (month: string) => requestVoid(budgetUrl("income", month), { method: "DELETE" });
