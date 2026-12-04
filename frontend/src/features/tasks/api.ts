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
/** An empty task, or one that already carries a title and due. */
export const createTask = (first?: Pick<TaskPatch, "title" | "due">) => requestJson<Task>(tasks, first ? jsonInit("POST", first) : { method: "POST" });
export const updateTask = (id: string, patch: TaskPatch) => requestJson<Task>(`${tasks}/${id}`, jsonInit("PATCH", patch));
export const deleteTask = (id: string) => requestVoid(`${tasks}/${id}`, { method: "DELETE" });
export const listOptions = () => requestJson<Option[]>(options);
export type OptionPatch = { name?: string; color?: string; done?: boolean; move?: "up" | "down" };
export const updateOption = (id: string, patch: OptionPatch) => requestJson<Option>(`${options}/${id}`, jsonInit("PATCH", patch));
export const optionUsage = (id: string) => requestJson<{ tasks: number }>(`${options}/${id}/usage`);
/** `replacement` is another value of the column, or "none" to empty the cells; leave it out when unused. */
export const deleteOption = (id: string, replacement?: string) =>
  requestVoid(`${options}/${id}${replacement ? `?replacement=${replacement}` : ""}`, { method: "DELETE" });
export const addOption = (property: Property, name: string) => requestJson<Option>(options, jsonInit("POST", { property, name }));
