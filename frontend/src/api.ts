export type Me = { email: string; name: string };

export type SessionResult =
  | { state: "signed-in"; me: Me }
  | { state: "signed-out" };

/** Asks the backend for an access token with the refresh cookie, then loads the current user. */
export async function loadSession(): Promise<SessionResult> {
  const refreshed = await fetch("/api/v1/auth/refresh", { method: "POST", credentials: "same-origin" });
  if (!refreshed.ok) return { state: "signed-out" };
  const { accessToken } = (await refreshed.json()) as { accessToken: string };

  const me = await fetch("/api/v1/me", { headers: { Authorization: `Bearer ${accessToken}` } });
  if (!me.ok) return { state: "signed-out" };
  return { state: "signed-in", me: (await me.json()) as Me };
}

export async function logout(): Promise<void> {
  const res = await fetch("/api/v1/auth/logout", { method: "POST", credentials: "same-origin" });
  if (!res.ok) throw new Error(`logout failed: ${res.status}`);
}

/** Google login is a full-page redirect handled by the backend. */
export const GOOGLE_LOGIN_URL = "/oauth2/authorization/google";
