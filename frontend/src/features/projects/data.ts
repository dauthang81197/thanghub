import { useState } from "react";
import type { Account, Goal, Strategy } from "./api";

/** A task of the project, as much of it as these tabs show. The app reads it from the task feature. */
export type ProjectTask = { id: string; title: string; goal: string | null; account: string | null; done: boolean };

export type ProjectData = {
  projectId: string;
  strategies: Strategy[];
  goals: Goal[];
  accounts: Account[];
  tasks: ProjectTask[];
  reload: () => Promise<void>;
  fail: (message: string) => void;
};

export function progressOf(tasks: ProjectTask[]) {
  const done = tasks.filter((t) => t.done).length;
  return { done, total: tasks.length, percent: tasks.length ? Math.round((done * 100) / tasks.length) : 0 };
}

/** Which thing a tab's dialog is open on: a stored one, or a new one. */
export function useEditing<T>(data: ProjectData, startOpen = false) {
  const [editing, setEditing] = useState<{ item?: T } | undefined>(startOpen ? {} : undefined);
  return {
    editing,
    edit: (item?: T) => setEditing({ item }),
    close: () => setEditing(undefined),
    saved: async () => {
      setEditing(undefined);
      await data.reload();
    },
  };
}
