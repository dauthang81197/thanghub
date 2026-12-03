import { useEffect, useState } from "react";
import type { ExpenseTab } from "../features/expense";

export type Section = ExpenseTab | "account" | "documentation" | "books" | "calendar" | "tasks";

export const PATHS: Partial<Record<Section, string>> = { documentation: "/documentation", books: "/books", calendar: "/calendar", tasks: "/tasks" };

const sectionOfPath = (path: string): Section => (Object.keys(PATHS) as Section[]).find((s) => PATHS[s] === path) ?? "overview";

/** Tiny router: some sections have their own path, everything else is the app; Back/Forward work. */
export function useSection() {
  const [section, setState] = useState<Section>(() => sectionOfPath(window.location.pathname));

  useEffect(() => {
    const onPop = () => setState(sectionOfPath(window.location.pathname));
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  function navigate(next: Section) {
    const path = PATHS[next] ?? "/";
    if (window.location.pathname !== path) window.history.pushState({}, "", path);
    setState(next);
  }

  return [section, navigate] as const;
}
