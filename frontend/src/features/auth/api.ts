import { apiFetch, clearAccessToken, isRefused, refreshAccessToken } from "../../shared/api";

export type Me = { email: string; name: string };
export type SessionResult = { state: "signed-in"; me: Me } | { state: "signed-out" };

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
  clearAccessToken();
}

/** Google login is a full-page redirect handled by the backend. */
export const GOOGLE_LOGIN_URL = "/oauth2/authorization/google";
