import type { TaskSource } from "../features/calendar";
import { createDueTask, listDatedTasks, moveTask } from "../features/tasks";

/** The tasks as the calendar sees them: the one place the two modules meet. */
export const calendarTasks: TaskSource = {
  list: async () =>
    (await listDatedTasks()).map((t) => {
      const when = t.due ?? t.start;
      return { id: t.id, title: t.title, date: when?.date ?? null, time: when?.time ?? null, due: !!t.due, done: t.done };
    }),
  create: createDueTask,
  move: (t) => moveTask(t.id, t.due ? "due" : "start", t.date!, t.time),
};
