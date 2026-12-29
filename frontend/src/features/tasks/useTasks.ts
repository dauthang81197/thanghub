import { useCallback, useEffect, useRef, useState } from "react";
import { errorMessage, FieldError, isGone } from "../../shared/api";
import {
  addColumn as createColumn,
  addOption,
  type Columns,
  columnUsage,
  createTask,
  deleteColumn,
  deleteOption,
  deleteTask,
  type Kind,
  listColumns,
  listDefaultTags,
  listOptions,
  listTasks,
  type Option,
  type OptionPatch,
  optionUsage,
  type Property,
  renameColumn as changeColumnName,
  setColumnHidden,
  setDefaultTags,
  type Task,
  type TaskPatch,
  updateOption,
  updateTask,
  type Value,
  type When,
} from "./api";
import { LINK_KEYS, type LinkKey, linkOptions, type Links } from "./links";
import { nowInVietnam } from "./filtering";

const GONE = "Task này không còn nữa; bảng đã được nạp lại.";
export const NOT_SENT = "Không gửi được thay đổi, hãy thử lại.";

const TIED: LinkKey[] = ["project", "goal", "account"];

/** The cells a patch touches; each added column is a cell of its own, so two of them never undo each other. */
const cellsOf = (patch: TaskPatch) => [
  // The server settles the project links together: moving a task to another project drops its goal and account.
  ...new Set(Object.keys(patch).filter((k) => k !== "values").flatMap((k) => (TIED.includes(k as LinkKey) ? TIED : [k]))),
  ...Object.keys(patch.values ?? {}).map((id) => `values.${id}`),
];

function pick(task: Task, cells: string[]) {
  const patch: Record<string, unknown> = {};
  const values: Record<string, Value | null> = {};
  for (const cell of cells) {
    if (cell.startsWith("values.")) values[cell.slice(7)] = task.values?.[cell.slice(7)] ?? null;
    else patch[cell] = task[cell as keyof Task];
  }
  return { ...patch, values } as TaskPatch;
}

function applied(task: Task, { values, ...patch }: TaskPatch): Task {
  const next = { ...task.values };
  for (const [id, value] of Object.entries(values ?? {})) {
    if (value === null || value === false || value === "" || (Array.isArray(value) && value.length === 0)) delete next[id];
    else next[id] = value;
  }
  return { ...task, ...patch, values: next };
}

const badDate = (v: unknown) => !!v && typeof v === "object" && "date" in v && !/^\d{4}-/.test((v as When).date);
/** What can be shown before the server has judged it: everything but a date it is going to refuse. */
function showable({ values, ...patch }: TaskPatch) {
  const fine = (entries: object) => Object.fromEntries(Object.entries(entries).filter(([, v]) => !badDate(v)));
  return { ...fine(patch), values: fine(values ?? {}) } as TaskPatch;
}

/** Where a task list sits: what tasks may be linked to, and the one project or Facebook page it is limited to, if any. */
export type TaskScope = {
  /** Must be stable (a module function). */
  loadLinks?: () => Promise<Links>;
  projectId?: string;
  fbPageId?: string;
  /** Only what there is to do today; a new task is due today. */
  today?: boolean;
};

/** The tasks and the values of their columns, and every way of changing them. */
export function useTasks({ loadLinks, projectId, fbPageId, today }: TaskScope = {}) {
  const [links, setLinks] = useState<Links>();
  const [tasks, setTasks] = useState<Task[] | null>(null);
  const [options, setOptions] = useState<Option[]>([]);
  const [columns, setColumns] = useState<Columns>({ columns: [], hidden: [] });
  const [defaultTags, setDefaultTagIds] = useState<string[]>([]);
  const [loadError, setLoadError] = useState(false);
  const [notice, setNotice] = useState<string>();
  /** Each task as the server last confirmed it, the changes not yet answered, and the queue of sends. */
  const stored = useRef(new Map<string, Task>());
  const waiting = useRef(new Map<string, number>());
  const queue = useRef(new Map<string, Promise<unknown>>());

  const reload = useCallback(async () => {
    try {
      // The default filter is a convenience: without it the page still opens, on every task.
      const [nextTasks, nextOptions, nextColumns, nextDefaults, nextLinks] = await Promise.all([
        listTasks(), listOptions(), listColumns(), listDefaultTags().catch(() => [] as string[]),
        // Nor do the links stop the page: without them their columns are simply not there.
        loadLinks?.().catch(() => undefined),
      ]);
      setLinks(nextLinks);
      setDefaultTagIds(nextDefaults);
      stored.current = new Map(nextTasks.map((t) => [t.id, t]));
      setOptions(nextOptions);
      setColumns(nextColumns);
      setTasks(nextTasks);
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, [loadLinks]);

  useEffect(() => {
    void reload();
  }, [reload]);

  const merge = (id: string, patch: TaskPatch) => setTasks((all) => all && all.map((t) => (t.id === id ? applied(t, patch) : t)));

  async function gone() {
    setNotice(GONE);
    await reload();
  }

  /**
   * Shows the change at once and sends only those cells, one send at a time per task. A cell follows the
   * answer once nothing newer is waiting for it; a refusal puts back what is stored and is thrown.
   */
  async function save(id: string, patch: TaskPatch) {
    const keys = cellsOf(patch);
    const count = (k: string, by: number) => waiting.current.set(`${id} ${k}`, (waiting.current.get(`${id} ${k}`) ?? 0) + by);
    const settle = () => {
      keys.forEach((k) => count(k, -1));
      const known = stored.current.get(id);
      if (known) merge(id, pick(known, keys.filter((k) => !waiting.current.get(`${id} ${k}`))));
    };
    keys.forEach((k) => count(k, 1));
    merge(id, showable(patch));
    const sent = (queue.current.get(id) ?? Promise.resolve()).catch(() => {}).then(() => updateTask(id, patch));
    queue.current.set(id, sent);
    try {
      stored.current.set(id, await sent);
      settle();
      setNotice(undefined);
    } catch (e) {
      settle();
      if (isGone(e)) return gone();
      if (e instanceof FieldError && e.field === "column") {
        // The cell leaves with its column, so the reason is told above the table too.
        setNotice(e.message);
        await reload();
      }
      throw e instanceof FieldError ? e : new FieldError(undefined, NOT_SENT);
    }
  }

  const creating = useRef(false);
  /** `created` runs in the same update that adds the row, so the row can open on its name. */
  async function add(created: (id: string) => void) {
    if (creating.current) return;
    creating.current = true;
    try {
      const task = await createTask(
        projectId ? { project: projectId } : fbPageId ? { fbPage: fbPageId } : today ? { due: { date: nowInVietnam().slice(0, 10), time: null } } : undefined,
      );
      stored.current.set(task.id, task);
      setTasks((all) => [...(all ?? []), task]);
      created(task.id);
      setNotice(undefined);
    } catch (e) {
      setNotice(errorMessage(e, "Không tạo được task, hãy thử lại."));
    } finally {
      creating.current = false;
    }
  }

  /** False when the task is still there. */
  async function remove(id: string) {
    try {
      await deleteTask(id);
      setTasks((all) => all && all.filter((t) => t.id !== id));
      setNotice(undefined);
      return true;
    } catch (e) {
      if (isGone(e)) {
        await gone();
        return true;
      }
      setNotice(errorMessage(e, "Không xóa được task, hãy thử lại."));
      return false;
    }
  }

  async function create(property: Property, name: string) {
    const option = await addOption(property, name).catch(async (e) => {
      if (e instanceof FieldError && e.field === "column") {
        setNotice(e.message);
        await reload();
      }
      throw e;
    });
    setOptions((all) => (all.some((o) => o.id === option.id) ? all : [...all, option]));
    return option.id;
  }

  /**
   * A change to the values of a column. Whatever happens, what is shown is then read again from the server, so
   * a refusal or a value deleted elsewhere leaves nothing stale; the reason is thrown for the panel to show.
   */
  async function onValues<T>(change: () => Promise<T>, after: () => Promise<unknown>) {
    let result: T;
    try {
      result = await change();
    } catch (e) {
      await reload();
      throw e instanceof FieldError ? e : new FieldError(undefined, NOT_SENT);
    }
    // The change is stored by now; a failed re-read is a loading problem, which reload reports as one.
    await after().catch(reload);
    return result;
  }

  const rereadValues = async () => setOptions(await listOptions());

  const addValue = (property: Property, name: string) => {
    const known = new Set(options.map((o) => o.id));
    return onValues(
      async () => {
        const option = await addOption(property, name);
        if (known.has(option.id)) throw new FieldError("name", `"${option.name}" đã có trong cột này`);
      },
      rereadValues,
    );
  };
  const changeValue = (id: string, patch: OptionPatch) => onValues(() => updateOption(id, patch), rereadValues);
  const valueUsage = (id: string) => onValues(async () => (await optionUsage(id)).tasks, async () => {});
  const rereadColumns = async () => setColumns(await listColumns());
  const addColumn = (name: string, kind: Kind) => onValues(() => createColumn(name, kind), rereadColumns);
  const renameColumn = (id: string, name: string) => onValues(() => changeColumnName(id, name), rereadColumns);
  const countColumn = (id: string) => onValues(async () => (await columnUsage(id)).tasks, async () => {});
  const removeColumn = (id: string) => onValues(() => deleteColumn(id), reload);
  const hideColumn = (key: string, hidden: boolean) => onValues(() => setColumnHidden(key, hidden), rereadColumns);

  const saveDefaultTags = (tags: string[]) =>
    onValues(async () => setDefaultTagIds(await setDefaultTags(tags)), async () => {});

  // Deleting moves tasks between values, so both are read again.
  const removeValue = (id: string, replacement?: string) => onValues(() => deleteOption(id, replacement), reload);

  // Inside a project or a page its own column says nothing; inside a project only its goals and accounts are on offer.
  const own: LinkKey | undefined = projectId ? "project" : fbPageId ? "fbPage" : undefined;
  const linked: LinkKey[] = links ? LINK_KEYS.filter((k) => k !== own) : [];

  return {
    linked,
    projectId,
    fbPageId,
    options: links ? [...options, ...linkOptions(links, projectId)] : options,
    tasks, defaultTags, saveDefaultTags, columns: columns.columns, hidden: columns.hidden, loadError, notice, reload, gone, save, add, remove,
    createOption: create, addValue, changeValue, valueUsage, removeValue, addColumn, renameColumn, countColumn, removeColumn, hideColumn,
  };
}

export type TaskActions = ReturnType<typeof useTasks>;
