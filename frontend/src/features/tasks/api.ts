import { jsonInit, requestJson, requestVoid } from "../../shared/api";

/** Names a column with a list of values: a built-in one by its word, an added one by its id. */
export type Property = string;
export type Kind = "text" | "number" | "select" | "multi" | "date" | "checkbox" | "link";
/** A column the owner added. */
export type Column = { id: string; name: string; kind: Kind; position: number };
/** `hidden` holds the keys of the columns not shown: built-in words and added ids. */
export type Columns = { columns: Column[]; hidden: string[] };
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
  /** What it holds in added columns, by column id; an empty cell is absent. */
  values: Record<string, Value>;
  /** The project it belongs to, and a goal and an account of that project. */
  project?: string | null;
  goal?: string | null;
  account?: string | null;
  /** The Facebook page it belongs to. */
  fbPage?: string | null;
  createdAt: string;
};
/** Text, link and number as a string; a checked box; a day; one value id, or several. */
export type Value = string | boolean | string[] | When;
/** Only the members present are changed; null clears a cell. */
export type TaskPatch = Partial<Pick<Task, "title" | "description" | "status" | "priority" | "effort" | "type" | "tags" | "start" | "due" | "project" | "goal" | "account" | "fbPage">> & {
  values?: Record<string, Value | null>;
};

const tasks = "/api/v1/task/tasks";
const options = "/api/v1/task/options";

export const listTasks = () => requestJson<Task[]>(tasks);
/** An empty task, or one that already carries a title, a due or what it is tied to. */
export const createTask = (first?: Pick<TaskPatch, "title" | "due" | "project" | "goal" | "fbPage">) => requestJson<Task>(tasks, first ? jsonInit("POST", first) : { method: "POST" });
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
const columns = "/api/v1/task/columns";
export const listColumns = () => requestJson<Columns>(columns);
export const addColumn = (name: string, kind: Kind) => requestJson<Column>(columns, jsonInit("POST", { name, kind }));
export const renameColumn = (id: string, name: string) => requestJson<Column>(`${columns}/${id}`, jsonInit("PATCH", { name }));
export const columnUsage = (id: string) => requestJson<{ tasks: number }>(`${columns}/${id}/usage`);
export const deleteColumn = (id: string) => requestVoid(`${columns}/${id}`, { method: "DELETE" });
export const setColumnHidden = (key: string, hidden: boolean) => requestVoid(`/api/v1/task/hidden/${key}`, jsonInit("PUT", { hidden }));
/** The tags the page opens filtered by; none means every task. */
export const listDefaultTags = () => requestJson<string[]>("/api/v1/task/default-tags");
export const setDefaultTags = (tags: string[]) => requestJson<string[]>("/api/v1/task/default-tags", jsonInit("PUT", { tags }));
