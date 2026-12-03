import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type Property = "status" | "tags" | "priority" | "type" | "effort";
export type Option = { id: string; property: Property; name: string; color: string; position: number; done: boolean };
/** A day in Vietnam, with the time of day when one was given. */
export type When = { date: string; time: string | null };
export type Task = {
  id: string;
  title: string;
  description: string | null;
  status: string;
  priority: string | null;
  effort: string | null;
  type: string | null;
  tags: string[];
  start: When | null;
  due: When | null;
  createdAt: string;
};
/** Only the members present are changed; null clears a cell. */
export type TaskPatch = Partial<Pick<Task, "title" | "description" | "status" | "priority" | "effort" | "type" | "tags" | "start" | "due">>;

const tasks = "/api/v1/task/tasks";
const options = "/api/v1/task/options";

export const listTasks = () => requestJson<Task[]>(tasks);
export const createTask = () => requestJson<Task>(tasks, { method: "POST" });
export const updateTask = (id: string, patch: TaskPatch) => requestJson<Task>(`${tasks}/${id}`, jsonInit("PATCH", patch));
export const deleteTask = (id: string) => requestVoid(`${tasks}/${id}`, { method: "DELETE" });
export const listOptions = () => requestJson<Option[]>(options);
export const addOption = (property: Property, name: string) => requestJson<Option>(options, jsonInit("POST", { property, name }));
