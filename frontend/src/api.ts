export type Me = { email: string; name: string };

export type SessionResult =
  | { state: "signed-in"; me: Me }
  | { state: "signed-out" };

/** The access token lives only in memory; the refresh cookie brings it back after a reload. */
let accessToken: string | null = null;

/** Only these mean "no session"; any other failure says nothing about whether the person is signed in. */
const isRefused = (res: Response) => res.status === 401 || res.status === 403;

async function refreshAccessToken(): Promise<boolean> {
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

/** Asks the backend for an access token with the refresh cookie, then loads the current user. */
export async function loadSession(): Promise<SessionResult> {
  if (!(await refreshAccessToken())) return { state: "signed-out" };
  const me = await apiFetch("/api/v1/me");
  if (isRefused(me)) return { state: "signed-out" };
  if (!me.ok) throw new Error(`loading the user failed: ${me.status}`);
  return { state: "signed-in", me: (await me.json()) as Me };
}

export async function logout(): Promise<void> {
  const res = await fetch("/api/v1/auth/logout", { method: "POST", credentials: "same-origin" });
  if (!res.ok) throw new Error(`logout failed: ${res.status}`);
  accessToken = null;
}

/** Google login is a full-page redirect handled by the backend. */
export const GOOGLE_LOGIN_URL = "/oauth2/authorization/google";
