import { useEffect, useState } from "react";
import { onSessionExpired } from "../../shared/api";
import { loadSession, logout, type Me } from "./api";

export type Session =
  | { kind: "loading" }
  | { kind: "unreachable" }
  | { kind: "signed-out"; expired?: boolean }
  | { kind: "signed-in"; me: Me };

export function useSession() {
  const [session, setSession] = useState<Session>({ kind: "loading" });
  const [logoutFailed, setLogoutFailed] = useState(false);
  // Bumped by "Thử lại" to ask for the session again.
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let alive = true;
    setSession({ kind: "loading" });
    loadSession()
      .then((s) => alive && setSession(s.state === "signed-in" ? { kind: "signed-in", me: s.me } : { kind: "signed-out" }))
      .catch(() => alive && setSession({ kind: "unreachable" }));
    return () => {
      alive = false;
    };
  }, [attempt]);

  const signedIn = session.kind === "signed-in";
  useEffect(() => {
    if (!signedIn) return;
    return onSessionExpired(() => setSession({ kind: "signed-out", expired: true }));
  }, [signedIn]);

  async function signOut() {
    try {
      await logout();
      setLogoutFailed(false);
      setSession({ kind: "signed-out" });
    } catch {
      setLogoutFailed(true);
    }
  }

  return { session, signOut, logoutFailed, retry: () => setAttempt((n) => n + 1) };
}
