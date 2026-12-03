import { useCallback, useEffect, useRef, useState } from "react";
import { type Budgets, type Category, type Entry, getBudgets, getSummary, listCategories, listEntries, type Summary } from "./api";

/** Everything the expense page shows for one month. `undefined` lets the server choose the current month (Vietnam time). */
export function useExpenseData(month: string | undefined, onAlerts?: (count: number) => void) {
  const [categories, setCategories] = useState<Category[]>([]);
  const [entries, setEntries] = useState<Entry[]>([]);
  const [summary, setSummary] = useState<Summary | null>(null);
  const [budgets, setBudgets] = useState<Budgets | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [busy, setBusy] = useState(false);

  const latest = useRef(0);
  // Kept in a ref so a new callback each render never re-triggers loading.
  const alertsRef = useRef(onAlerts);
  alertsRef.current = onAlerts;

  const reload = useCallback(async () => {
    const request = ++latest.current;
    setBusy(true);
    try {
      // Budgets are extra: if they fail to load the dashboard still shows.
      const [c, e, s, b] = await Promise.all([listCategories(), listEntries(month), getSummary(month), getBudgets(month).catch(() => null)]);
      if (request !== latest.current) return; // a newer month was asked for meanwhile
      setCategories(c);
      setEntries(e);
      setSummary(s);
      setBudgets(b && Array.isArray(b.categories) ? b : null);
      alertsRef.current?.(b && Array.isArray(b.alerts) ? b.alerts.length : 0);
      setLoadError(false);
    } catch {
      if (request === latest.current) setLoadError(true);
    } finally {
      if (request === latest.current) setBusy(false);
    }
  }, [month]);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { categories, entries, summary, budgets, loadError, busy, reload };
}
