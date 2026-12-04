import { useCallback, useEffect, useRef, useState } from "react";
import { isGone } from "../../shared/api";
import { actOnReminder, listReminders, type Reminder } from "./api";

/** With the server scanning every 15 s, asking every 20 s shows a reminder well within a minute. */
export const POLL_MS = 20_000;

export function useReminders() {
  const [items, setItems] = useState<Reminder[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  // Only the newest answer counts, so a slow poll cannot bring back a reminder just dealt with.
  const latest = useRef(0);

  const reload = useCallback(async () => {
    const mine = ++latest.current;
    try {
      const next = await listReminders();
      if (mine !== latest.current) return;
      setItems(next);
      setLoadFailed(false);
    } catch {
      // keep what is on screen and say it may be old; the next poll tries again
      if (mine === latest.current) setLoadFailed(true);
    }
  }, []);

  useEffect(() => {
    void reload();
    const timer = setInterval(() => void reload(), POLL_MS);
    // A background tab throttles timers, so ask again as soon as it is looked at.
    const onVisible = () => document.visibilityState === "visible" && void reload();
    document.addEventListener("visibilitychange", onVisible);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisible);
    };
  }, [reload]);

  async function act(id: string, action: "seen" | "snooze") {
    setError(null);
    try {
      await actOnReminder(id, action);
      setItems((list) => list.filter((r) => r.id !== id));
    } catch (e) {
      // 404: it is already gone (handled elsewhere), the reload below shows that.
      if (!isGone(e)) setError("Không lưu được, hãy thử lại.");
    }
    await reload();
  }

  return { items, error, loadFailed, act, reload, clearError: () => setError(null) };
}
