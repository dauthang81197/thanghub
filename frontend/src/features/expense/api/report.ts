import { requestJson } from "../../../shared/api";

/** One month of the report, or the whole range when `month` is null. */
export type ReportRow = {
  month: string | null;
  income: string;
  expense: string;
  saved: string;
  withdrawn: string;
  netSaving: string;
  savingRate: string | null;
  days: number;
  dailyExpense: string;
};
export type ReportCategory = { categoryId: string; name: string; byMonth: string[]; total: string; share: string | null; monthlyAverage: string };
export type Report = {
  from: string;
  to: string;
  months: ReportRow[];
  total: ReportRow;
  categories: ReportCategory[];
  days: { date: string; expense: string }[];
};

/** Every month that has entries, the newest 24 at most. */
export const getReport = () => requestJson<Report>("/api/v1/expense/report");
