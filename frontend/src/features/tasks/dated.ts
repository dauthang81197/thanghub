import { createTask, listOptions, listTasks, updateTask } from "./api";

/** Each task with its dates and whether its status counts as done, for views outside the table. */
export async function listDatedTasks() {
  const [tasks, options] = await Promise.all([listTasks(), listOptions()]);
  const done = new Set(options.filter((o) => o.done).map((o) => o.id));
  return tasks.map((t) => ({ id: t.id, title: t.title, start: t.start, due: t.due, done: done.has(t.status) }));
}

/** The tasks of one project with what they are tied to, for views outside the table. */
export async function listProjectTasks(projectId: string) {
  const [tasks, options] = await Promise.all([listTasks(), listOptions()]);
  const done = new Set(options.filter((o) => o.done).map((o) => o.id));
  return tasks
    .filter((t) => t.project === projectId)
    .map((t) => ({ id: t.id, title: t.title, goal: t.goal ?? null, account: t.account ?? null, done: done.has(t.status) }));
}

export const createGoalTask = async (projectId: string, goalId: string, title: string) => {
  await createTask({ title, project: projectId, goal: goalId });
};

export const createDueTask = async (title: string, date: string, time?: string) => {
  await createTask({ title, due: { date, time: time ?? null } });
};

export const moveTask = async (id: string, field: "due" | "start", date: string, time: string | null) => {
  await updateTask(id, { [field]: { date, time } });
};
