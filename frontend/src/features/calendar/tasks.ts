/** What the calendar needs to know of tasks. The app supplies it, so the calendar does not depend on that module. */
export type CalendarTask = {
  id: string;
  title: string;
  /** Vietnam day it stands on: its due date, else its start date; null when it has neither. */
  date: string | null;
  time: string | null;
  /** Whether {@link date} is a due date. */
  due: boolean;
  done: boolean;
};

export type TaskSource = {
  /** Must keep the same identity between renders. */
  list: () => Promise<CalendarTask[]>;
  /** A new task due on `date`, at `time` (HH:mm) when one is given. */
  create: (title: string, date: string, time?: string) => Promise<void>;
  /** Puts the date it stands on (due, else start) at the task's new date and time. */
  move: (task: CalendarTask) => Promise<void>;
};
