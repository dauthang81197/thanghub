/** The access token lives only in memory; the refresh cookie brings it back after a reload. */
let accessToken: string | null = null;

export const clearAccessToken = () => {
  accessToken = null;
};

/** Only these mean "no session"; any other failure says nothing about whether the person is signed in. */
export const isRefused = (res: Response) => res.status === 401 || res.status === 403;

export async function refreshAccessToken(): Promise<boolean> {
  const res = await fetch("/api/v1/auth/refresh", { method: "POST", credentials: "same-origin" });
  if (isRefused(res)) {
    accessToken = null;
    return false;
  }
  if (!res.ok) throw new Error(`refresh failed: ${res.status}`);
  accessToken = ((await res.json()) as { accessToken: string }).accessToken;
  return true;
}

let sessionExpired: (() => void) | null = null;

/** The app listens here, so any request that finds the session gone returns it to sign-in. Returns the undo. */
export function onSessionExpired(listener: () => void): () => void {
  sessionExpired = listener;
  return () => {
    if (sessionExpired === listener) sessionExpired = null;
  };
}

/** Calls the API with the access token; on a 401 refreshes once and retries. */
export async function apiFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const send = () => {
    const headers = new Headers(init.headers);
    if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
    return fetch(path, { ...init, headers, credentials: "same-origin" });
  };
  const res = await send();
  if (res.status !== 401) return res;
  if (await refreshAccessToken()) return send();
  sessionExpired?.();
  return res;
}

/**
 * Sends a file with the access token and reports how much has gone, which `fetch` cannot. On a 401 refreshes once
 * and sends again. Resolves with the status and the body as text.
 */
export async function apiUpload(
  path: string,
  method: string,
  body: FormData,
  onProgress?: (fraction: number) => void,
): Promise<{ status: number; text: string }> {
  const send = () =>
    new Promise<{ status: number; text: string }>((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open(method, path);
      xhr.withCredentials = true;
      if (accessToken) xhr.setRequestHeader("Authorization", `Bearer ${accessToken}`);
      xhr.upload.onprogress = (e) => {
        if (e.lengthComputable) onProgress?.(e.loaded / e.total);
      };
      xhr.onload = () => resolve({ status: xhr.status, text: xhr.responseText });
      xhr.onerror = () => reject(new Error("upload failed"));
      xhr.send(body);
    });
  const res = await send();
  if (res.status !== 401) return res;
  if (await refreshAccessToken()) return send();
  sessionExpired?.();
  return res;
}
