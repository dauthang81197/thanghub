import { FieldError } from "./errors";
import { apiFetch, apiUpload } from "./http";

async function fail(res: Response): Promise<never> {
  let body: { detail?: string; field?: string } = {};
  try {
    body = await res.json();
  } catch {
    // not a problem document
  }
  throw new FieldError(body.field, body.detail ?? `Yêu cầu không thành công (${res.status})`, res.status);
}

export const jsonInit = (method: string, body: unknown): RequestInit => ({
  method,
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(body),
});

/** A call that answers with JSON; any error status becomes a {@link FieldError}. */
export async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await apiFetch(path, init);
  return res.ok ? ((await res.json()) as T) : fail(res);
}

/** A call whose answer has no body worth reading. */
export async function requestVoid(path: string, init?: RequestInit): Promise<void> {
  const res = await apiFetch(path, init);
  if (!res.ok) await fail(res);
}

/** Uploads a form with progress; an error status becomes a {@link FieldError}, a dropped connection too. */
export async function uploadJson<T>(path: string, method: string, body: FormData, onProgress?: (fraction: number) => void): Promise<T> {
  let res: { status: number; text: string };
  try {
    res = await apiUpload(path, method, body, onProgress);
  } catch {
    throw new FieldError("file", "Mất kết nối khi tải lên, hãy thử lại.");
  }
  let parsed: { detail?: string; field?: string } = {};
  try {
    parsed = JSON.parse(res.text);
  } catch {
    // not JSON
  }
  if (res.status >= 200 && res.status < 300) return parsed as T;
  throw new FieldError(parsed.field ?? "file", parsed.detail ?? `Tải lên không thành công (${res.status})`, res.status);
}
