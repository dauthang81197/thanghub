import { useCallback, useEffect, useRef, useState } from "react";
import { errorMessage, FieldError, isGone } from "../../shared/api";
import {
  addOption,
  createTask,
  deleteOption,
  deleteTask,
  listOptions,
  listTasks,
  type Option,
  type OptionPatch,
  optionUsage,
  type Property,
  type Task,
  type TaskPatch,
  updateOption,
  updateTask,
  type When,
} from "./api";

const GONE = "Task này không còn nữa; bảng đã được nạp lại.";
export const NOT_SENT = "Không gửi được thay đổi, hãy thử lại.";

const pick = (task: Task, keys: (keyof TaskPatch)[]) => Object.fromEntries(keys.map((k) => [k, task[k]])) as TaskPatch;
/** What can be shown before the server has judged it: everything but a date it is going to refuse. */
const showable = (patch: TaskPatch) =>
  Object.fromEntries(Object.entries(patch).filter(([k, v]) => (k !== "start" && k !== "due") || !v || /^\d{4}-/.test((v as When).date))) as TaskPatch;

/** The tasks and the values of their columns, and every way of changing them. */
export function useTasks() {
  const [tasks, setTasks] = useState<Task[] | null>(null);
  const [options, setOptions] = useState<Option[]>([]);
  const [loadError, setLoadError] = useState(false);
  const [notice, setNotice] = useState<string>();
  /** Each task as the server last confirmed it, the changes not yet answered, and the queue of sends. */
  const stored = useRef(new Map<string, Task>());
  const waiting = useRef(new Map<string, number>());
  const queue = useRef(new Map<string, Promise<unknown>>());

  const reload = useCallback(async () => {
    try {
      const [nextTasks, nextOptions] = await Promise.all([listTasks(), listOptions()]);
      stored.current = new Map(nextTasks.map((t) => [t.id, t]));
      setOptions(nextOptions);
      setTasks(nextTasks);
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  const merge = (id: string, patch: TaskPatch) => setTasks((all) => all && all.map((t) => (t.id === id ? { ...t, ...patch } : t)));

  async function gone() {
    setNotice(GONE);
    await reload();
  }

  /**
   * Shows the change at once and sends only those cells, one send at a time per task. A cell follows the
   * answer once nothing newer is waiting for it; a refusal puts back what is stored and is thrown.
   */
  async function save(id: string, patch: TaskPatch) {
    const keys = Object.keys(patch) as (keyof TaskPatch)[];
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
      throw e instanceof FieldError ? e : new FieldError(undefined, NOT_SENT);
    }
  }

  const creating = useRef(false);
  /** `created` runs in the same update that adds the row, so the row can open on its name. */
  async function add(created: (id: string) => void) {
    if (creating.current) return;
    creating.current = true;
    try {
      const task = await createTask();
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
    const option = await addOption(property, name);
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
  // Deleting moves tasks between values, so both are read again.
  const removeValue = (id: string, replacement?: string) => onValues(() => deleteOption(id, replacement), reload);

  return { tasks, options, loadError, notice, reload, gone, save, add, remove, createOption: create, addValue, changeValue, valueUsage, removeValue };
}

export type TaskActions = ReturnType<typeof useTasks>;
