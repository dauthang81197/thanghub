import { requestJson } from "../../../shared/api";

export type ImportMonth = {
  month: string;
  rows: number;
  added: number;
  income: string;
  expense: string;
  saved: string;
  withdrawn: string;
  netSaving: string;
};
export type ImportOutcome = {
  added: number;
  duplicates: number;
  newCategories: string[];
  problems: { row: number; reason: string }[];
  months: ImportMonth[];
};

export const MAX_WORKBOOK_BYTES = 2 * 1024 * 1024;

/** Why this file cannot be sent, if it cannot. The server checks again. */
export function workbookProblem(file: File) {
  if (!file.name.toLowerCase().endsWith(".xlsx")) return "Chỉ nhận file Excel .xlsx.";
  if (file.size > MAX_WORKBOOK_BYTES) return "File tối đa 2 MB.";
  return undefined;
}

function upload(path: string, file: File) {
  const body = new FormData();
  body.append("file", file);
  return requestJson<ImportOutcome>(path, { method: "POST", body });
}

/** What importing the file would do; nothing is written. */
export const previewImport = (file: File) => upload("/api/v1/expense/import/preview", file);
export const importWorkbook = (file: File) => upload("/api/v1/expense/import", file);
