import { jsonInit, requestJson, requestVoid } from "../../../shared/api";
import { monthQuery } from "./month";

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

export type CategoryTotal = { categoryId: string; name: string; total: string };
export type Summary = {
  month: string;
  totalIncome: string;
  totalExpense: string;
  balance: string;
  expenseByCategory: CategoryTotal[];
  incomeByCategory: CategoryTotal[];
};

const url = "/api/v1/expense/entries";
const body = (entry: NewEntry) => ({ ...entry, date: entry.date || undefined });

/** Entries of a month ("YYYY-MM"); without one the server picks the current month. */
export const listEntries = (month?: string) => requestJson<Entry[]>(`${url}${monthQuery(month)}`);
export const getSummary = (month?: string) => requestJson<Summary>(`/api/v1/expense/summary${monthQuery(month)}`);
export const createEntry = (entry: NewEntry) => requestJson<Entry>(url, jsonInit("POST", body(entry)));
export const updateEntry = (id: string, entry: NewEntry) => requestJson<Entry>(`${url}/${id}`, jsonInit("PUT", body(entry)));
export const deleteEntry = (id: string) => requestVoid(`${url}/${id}`, { method: "DELETE" });
