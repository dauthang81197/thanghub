import { apiFetch, FieldError, requestJson } from "../../../shared/api";

export type BackupFile = { day: string; createdAt: string; size: number; entries: number };
export type Backups = {
  configured: boolean;
  /** Whether the server uploads by itself after changes. */
  auto: boolean;
  /** The newest backup holds everything recorded now. */
  upToDate: boolean;
  failure: { reason: string; at: string } | null;
  /** Newest day first. */
  files: BackupFile[];
};

const url = "/api/v1/expense/backup";

export const getBackups = () => requestJson<Backups>(url);
export const backUpNow = () => requestJson<Backups>(url, { method: "POST" });

/** The files need the access token, so a plain link cannot fetch them. */
async function save(path: string, name: string) {
  const res = await apiFetch(path);
  if (!res.ok) {
    const body: { detail?: string } = await res.json().catch(() => ({}));
    throw new FieldError(undefined, body.detail ?? `Không tải được file (${res.status})`, res.status);
  }
  const address = URL.createObjectURL(await res.blob());
  const link = document.createElement("a");
  link.href = address;
  link.download = name;
  link.click();
  // Some browsers start reading only after the click returns.
  setTimeout(() => URL.revokeObjectURL(address), 1000);
}

/** The workbook as the data is now. */
export const downloadWorkbook = (today: string) => save("/api/v1/expense/export", `chi-tieu-${today}.xlsx`);
export const downloadBackup = (day: string) => save(`${url}/${day}`, `chi-tieu-${day}.xlsx`);
