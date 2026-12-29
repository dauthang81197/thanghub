import { useEffect, useState } from "react";
import type { ExpenseTab } from "../features/expense";

export type Section = ExpenseTab | "account" | "documentation" | "books" | "english" | "review" | "flashcards" | "courses" | "courseAdmin" | "calendar" | "tasks" | "projects" | "projectAdmin" | "fbPages" | "today";

export const PATHS: Partial<Record<Section, string>> = { documentation: "/documentation", books: "/books", english: "/english", review: "/review", flashcards: "/flashcards", courses: "/courses", courseAdmin: "/config/courses", calendar: "/calendar", tasks: "/tasks", projects: "/projects", projectAdmin: "/config/projects", fbPages: "/pages", today: "/today" };

const sectionOfPath = (path: string): Section => (Object.keys(PATHS) as Section[]).find((s) => PATHS[s] === path) ?? "overview";

const here = () => ({ section: sectionOfPath(window.location.pathname), search: window.location.search });

/**
 * Tiny router: some sections have their own path, everything else is the app; Back/Forward work. The query is
 * kept too, so a page that keeps its place there (such as the open lesson) follows Back within the same section.
 */
export function useSection() {
  const [location, setLocation] = useState(here);

  useEffect(() => {
    const onPop = () => setLocation(here());
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  function navigate(next: Section, query = "") {
    const path = (PATHS[next] ?? "/") + query;
    if (window.location.pathname + window.location.search !== path) window.history.pushState({}, "", path);
    setLocation({ section: next, search: query });
  }

  return [location.section, navigate, location.search] as const;
}
