import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Option, Task } from "./api";
import { TasksPage } from "./TasksPage";

const option = (id: string, property: Option["property"], name: string, color = "gray"): Option => ({ id, property, name, color, position: 1, done: name === "Done" });

const OPTIONS: Option[] = [
  option("todo", "status", "Not started"),
  option("doing", "status", "In progress", "blue"),
  option("done", "status", "Done", "green"),
  option("high", "priority", "High", "pink"),
  option("small", "effort", "Small", "green"),
  option("feature", "type", "Feature request", "green"),
  option("be", "tags", "BE", "purple"),
];

const task = (id: string, title: string, extra: Partial<Task> = {}): Task => ({
  id, title, description: null, status: "todo", priority: null, effort: null, type: null, tags: [], start: null, due: null, values: {},
  createdAt: "2026-12-01T00:00:00Z", ...extra,
});

/** A tiny in-memory backend for tasks behind fetch. */
function fakeTasks(seed: Task[] = [], opts: { defaultTags?: string[]; failList?: boolean; refuse?: { field: string; detail: string }; gone?: boolean } = {}) {
  let tasks = [...seed];
  const options = [...OPTIONS];
  const patches: Record<string, unknown>[] = [];
  let defaultTags = opts.defaultTags ?? [];
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    if (url === "/api/v1/task/default-tags") {
      if (method === "PUT") defaultTags = body.tags;
      return respond(defaultTags);
    }
    if (url === "/api/v1/task/columns") return respond({ columns: [], hidden: [] });
    if (url === "/api/v1/task/options") {
      if (method === "GET") return respond(options);
      const found = options.find((o) => o.property === body.property && o.name.toLowerCase() === body.name.toLowerCase());
      if (found) return respond(found);
      const made = option(`o-${options.length}`, body.property, body.name, "pink");
      options.push(made);
      return respond(made, 201);
    }
    if (url === "/api/v1/task/tasks") {
      if (method === "GET") return opts.failList ? respond({}, 500) : respond(tasks);
      const made = task(`new-${tasks.length}`, "");
      tasks.push(made);
      return respond(made, 201);
    }
    const id = url.split("/").pop();
    if (opts.gone) {
      tasks = tasks.filter((t) => t.id !== id);
      return respond({ detail: "Task không còn tồn tại" }, 404);
    }
    if (method === "DELETE") {
      tasks = tasks.filter((t) => t.id !== id);
      return new Response(null, { status: 204 });
    }
    patches.push(body);
    if (opts.refuse) return respond(opts.refuse, 400);
    tasks = tasks.map((t) => (t.id === id ? { ...t, ...body } : t));
    return respond(tasks.find((t) => t.id === id));
  });
  vi.stubGlobal("fetch", fetchMock);
  return { patches, current: () => tasks, defaults: () => defaultTags };
}

function phone() {
  vi.stubGlobal("matchMedia", () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));
}

afterEach(() => vi.unstubAllGlobals());

const cell = (name: string) => screen.findByRole("button", { name });

describe("TasksPage on a desktop", () => {
  it("shows the empty state, then adds a row with the cursor on its name", async () => {
    const { patches } = fakeTasks();
    render(<TasksPage />);
    expect(await screen.findByText(/Chưa có task nào/)).toBeInTheDocument();
    await userEvent.click(screen.getAllByRole("button", { name: "New" })[0]);
    const input = await screen.findByRole("textbox", { name: /^Task name/ });
    expect(input).toHaveFocus();
    expect(screen.getByRole("button", { name: /^Status của/ })).toHaveTextContent("Not started");
    await userEvent.type(input, "Create Login{Enter}");
    expect(await cell("Task name của Create Login")).toHaveFocus();
    expect(patches).toEqual([{ title: "Create Login" }]);
  });

  it("lists the nine columns in order and mounts no editor until a cell is pressed", async () => {
    fakeTasks(Array.from({ length: 500 }, (_, i) => task(`t${i}`, `Task ${i}`)));
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    const heads = within(table).getAllByRole("columnheader").map((h) => h.textContent);
    expect(heads.slice(0, 9)).toEqual(["Task name", "Status", "Tags", "Start date", "Due date", "Priority", "Task type", "Description", "Effort level"]);
    expect(table.querySelectorAll("input, select, textarea")).toHaveLength(0);
    // 500 tasks are cut into pages of 20, so only 20 rows are mounted.
    expect(table.querySelectorAll("tbody tr")).toHaveLength(20);
    expect(screen.getByText("1–20 / 500 task")).toBeInTheDocument();
  }, 20000);

  it("saves text on leaving, and drops it on Escape", async () => {
    const { patches } = fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Task name của A"));
    await userEvent.type(screen.getByRole("textbox"), " nữa{Escape}");
    expect(await cell("Task name của A")).toHaveFocus();
    expect(patches).toEqual([]);
    await userEvent.click(await cell("Description của A"));
    await userEvent.type(screen.getByRole("textbox"), "một{Shift>}{Enter}{/Shift}hai");
    await userEvent.click(screen.getByRole("heading", { name: "Task" }));
    await waitFor(() => expect(patches).toEqual([{ description: "một\nhai" }]));
  });

  it("chooses and clears coloured values, and status cannot be emptied", async () => {
    const { patches } = fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Status của A"));
    const status = screen.getByRole("combobox", { name: "Status của A" });
    expect(within(status).queryByRole("option", { name: "—" })).toBeNull();
    await userEvent.selectOptions(status, "done");
    expect(await cell("Status của A")).toHaveTextContent("Done");
    await userEvent.click(await cell("Priority của A"));
    await userEvent.selectOptions(screen.getByRole("combobox"), "high");
    expect(await cell("Priority của A")).toHaveTextContent("High");
    await userEvent.click(await cell("Priority của A"));
    await userEvent.selectOptions(screen.getByRole("combobox"), "");
    await waitFor(() => expect(patches).toEqual([{ status: "done" }, { priority: "high" }, { priority: null }]));
  });

  it("creates a tag by typing and reuses one typed in another case", async () => {
    const { patches, current } = fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Tags của A"));
    await userEvent.type(screen.getByRole("combobox"), "be");
    expect(screen.queryByRole("option", { name: /Tạo/ })).toBeNull();
    await userEvent.keyboard("{Enter}");
    await waitFor(() => expect(current()[0].tags).toEqual(["be"]));
    await userEvent.clear(screen.getByRole("combobox"));
    await userEvent.type(screen.getByRole("combobox"), "FE User");
    await userEvent.click(screen.getByRole("option", { name: 'Tạo "FE User"' }));
    await waitFor(() => expect(patches.at(-1)).toEqual({ tags: ["be", "o-7"] }));
    await userEvent.click(screen.getByRole("heading", { name: "Task" }));
    expect(await cell("Tags của A")).toHaveTextContent("BEFE User");
  });

  it("sets a single task type and removes it", async () => {
    const { patches } = fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Task type của A"));
    await userEvent.click(screen.getByRole("option", { name: "Feature request" }));
    expect(await cell("Task type của A")).toHaveTextContent("Feature request");
    await userEvent.click(await cell("Task type của A"));
    await userEvent.click(screen.getByRole("button", { name: "Clear" }));
    await waitFor(() => expect(patches).toEqual([{ type: "feature" }, { type: null }]));
  });

  it("shows dates with and without a time, and changes or clears them", async () => {
    const { patches } = fakeTasks([task("a", "A", { start: { date: "2026-04-25", time: null }, due: { date: "2026-04-25", time: "09:00" } })]);
    render(<TasksPage />);
    expect(await cell("Start date của A")).toHaveTextContent("25/04/2026");
    expect(await cell("Due date của A")).toHaveTextContent("25/04/2026 09:00");
    await userEvent.click(await cell("Start date của A"));
    fireEvent.change(screen.getByLabelText("Start date của A: giờ"), { target: { value: "10:30" } });
    await userEvent.keyboard("{Enter}");
    expect(await cell("Start date của A")).toHaveTextContent("25/04/2026 10:30");
    await userEvent.click(await cell("Due date của A"));
    await userEvent.click(screen.getByRole("button", { name: "Xóa ngày" }));
    await waitFor(() => expect(patches).toEqual([{ start: { date: "2026-04-25", time: "10:30" } }, { due: null }]));
  });

  it("puts a refused cell back and says why", async () => {
    fakeTasks([task("a", "A")], { refuse: { field: "title", detail: "Tên task tối đa 300 ký tự" } });
    render(<TasksPage />);
    await userEvent.click(await cell("Task name của A"));
    await userEvent.type(screen.getByRole("textbox"), "x{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Tên task tối đa 300 ký tự");
    expect(await cell("Task name của A")).toHaveTextContent("A");
    expect(screen.queryByRole("button", { name: "Task name của Ax" })).toBeNull();
  });

  it("keeps both of two cells changed before either answer", async () => {
    const { current } = fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Description của A"));
    await userEvent.type(screen.getByRole("textbox"), "mô tả");
    await userEvent.click(await cell("Priority của A"));
    await userEvent.selectOptions(screen.getByRole("combobox"), "high");
    expect(await cell("Description của A")).toHaveTextContent("mô tả");
    expect(await cell("Priority của A")).toHaveTextContent("High");
    await waitFor(() => expect(current()[0]).toMatchObject({ description: "mô tả", priority: "high" }));
  });

  it("puts back what is stored when two changes of one cell cannot be sent", async () => {
    fakeTasks([task("a", "A")]);
    const backend = globalThis.fetch;
    const held: (() => void)[] = [];
    vi.stubGlobal("fetch", (url: string, init?: RequestInit) =>
      init?.method === "PATCH" ? new Promise((_, reject) => held.push(() => reject(new TypeError("offline")))) : backend(url, init),
    );
    render(<TasksPage />);
    await userEvent.click(await cell("Task name của A"));
    await userEvent.type(screen.getByRole("textbox"), "B{Enter}");
    await userEvent.click(await cell("Task name của AB"));
    await userEvent.type(screen.getByRole("textbox"), "C{Enter}");
    await waitFor(() => expect(held).toHaveLength(1));
    held[0]();
    await waitFor(() => expect(held).toHaveLength(2));
    held[1]();
    expect(await cell("Task name của A")).toHaveAccessibleDescription("A");
    expect(screen.getByRole("alert")).toHaveTextContent("Không gửi được thay đổi");
  });

  it("does not drop a value by Enter on its name, or a type by erasing its text", async () => {
    const { patches } = fakeTasks([task("a", "A", { tags: ["be"], type: "feature" })]);
    render(<TasksPage />);
    await userEvent.click(await cell("Tags của A"));
    await userEvent.type(screen.getByRole("combobox"), "be{Enter}");
    await userEvent.click(screen.getByRole("heading", { name: "Task" }));
    await userEvent.click(await cell("Task type của A"));
    await userEvent.clear(screen.getByRole("combobox"));
    expect(screen.getByRole("combobox")).toHaveValue("");
    expect(patches).toEqual([]);
  });

  it("says why a value could not be created", async () => {
    fakeTasks([task("a", "A")]);
    const backend = globalThis.fetch;
    vi.stubGlobal("fetch", (url: string, init?: RequestInit) =>
      init?.method === "POST" ? Promise.reject(new TypeError("offline")) : backend(url, init),
    );
    render(<TasksPage />);
    await userEvent.click(await cell("Tags của A"));
    await userEvent.type(screen.getByRole("combobox"), "mới");
    await userEvent.click(screen.getByRole("option", { name: 'Tạo "mới"' }));
    await userEvent.click(screen.getByRole("heading", { name: "Task" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tạo được giá trị mới");
  });

  it("deletes only after asking", async () => {
    const { current } = fakeTasks([task("a", "A"), task("b", "")]);
    render(<TasksPage />);
    await userEvent.click(await cell("Xóa A"));
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    expect(current()).toHaveLength(2);
    await userEvent.click(await cell("Xóa A"));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa A" }));
    await waitFor(() => expect(screen.queryByRole("button", { name: "Task name của A" })).toBeNull());
    expect(current().map((t) => t.id)).toEqual(["b"]);
  });

  it("says a task is gone and reloads", async () => {
    fakeTasks([task("a", "A")], { gone: true });
    render(<TasksPage />);
    await userEvent.click(await cell("Task name của A"));
    await userEvent.type(screen.getByRole("textbox"), "x{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Task này không còn nữa");
    expect(await screen.findByText(/Chưa có task nào/)).toBeInTheDocument();
  });

  it("offers to try again when the list does not load", async () => {
    fakeTasks([], { failList: true });
    render(<TasksPage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được danh sách task");
    expect(screen.queryByRole("button", { name: "New" })).toBeNull();
    fakeTasks([task("a", "A")]);
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await cell("Task name của A")).toBeInTheDocument();
  });
});

describe("TasksPage filtered by tag", () => {
  const seed = [task("a", "Có tag", { tags: ["be"] }), task("b", "Không tag")];

  it("opens on the default tags, and shows everything when none is picked", async () => {
    fakeTasks(seed, { defaultTags: ["be"] });
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    expect(within(table).getAllByRole("row")).toHaveLength(2);
    expect(screen.getByRole("button", { name: "BE" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.queryByRole("button", { name: "Đặt làm mặc định" })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Tất cả" }));
    expect(within(table).getAllByRole("row")).toHaveLength(3);
    expect(screen.getByRole("button", { name: "Đặt làm mặc định" })).toBeInTheDocument();
  });

  it("opens on every task when no default was set, and saves the picked tags as the default", async () => {
    const fetchMock = fakeTasks(seed);
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    expect(within(table).getAllByRole("row")).toHaveLength(3);

    await userEvent.click(screen.getByRole("button", { name: "BE" }));
    expect(within(table).getAllByRole("row")).toHaveLength(2);
    await userEvent.click(screen.getByRole("button", { name: "Đặt làm mặc định" }));
    await waitFor(() => expect(screen.queryByRole("button", { name: "Đặt làm mặc định" })).not.toBeInTheDocument());
    expect(fetchMock.defaults()).toEqual(["be"]);
  });

  it("keeps a task made while filtered in view", async () => {
    fakeTasks(seed, { defaultTags: ["be"] });
    render(<TasksPage />);
    await screen.findByRole("table", { name: "Bảng task" });
    await userEvent.click(screen.getAllByRole("button", { name: "New" })[0]);
    expect(await screen.findByRole("textbox", { name: /^Task name/ })).toBeInTheDocument();
  });
});

describe("TasksPage pages, sorting and advanced filter", () => {
  const many = Array.from({ length: 45 }, (_, i) => task(`t${i}`, `Task ${String(i).padStart(2, "0")}`));
  const names = (table: HTMLElement) => within(table).getAllByRole("row").slice(1).map((r) => within(r).getAllByRole("button")[0].textContent);

  it("shows 20 rows a page and moves between pages", async () => {
    fakeTasks(many);
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    expect(table.querySelectorAll("tbody tr")).toHaveLength(20);
    expect(screen.getByText("1–20 / 45 task")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Trang trước" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "Trang sau" }));
    await userEvent.click(screen.getByRole("button", { name: "Trang sau" }));
    expect(table.querySelectorAll("tbody tr")).toHaveLength(5);
    expect(screen.getByText("41–45 / 45 task")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "50" }));
    expect(table.querySelectorAll("tbody tr")).toHaveLength(45);
  }, 20000);

  it("opens with overdue tasks first and the done ones last", async () => {
    fakeTasks([
      task("done", "Xong rồi", { status: "done", due: { date: "2020-01-01", time: null } }),
      task("plain", "Bình thường"),
      task("late", "Quá hạn", { due: { date: "2020-01-01", time: null } }),
    ]);
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    expect(names(table)).toEqual(["Quá hạn", "Bình thường", "Xong rồi"]);
  });

  it("sorts by a column, both ways, then goes back to the default order", async () => {
    fakeTasks([task("b", "B"), task("a", "A"), task("c", "C")]);
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    const sort = screen.getByRole("button", { name: "Sắp xếp theo Task name" });
    await userEvent.click(sort);
    expect(names(table)).toEqual(["A", "B", "C"]);
    expect(within(table).getByRole("columnheader", { name: /Task name/ })).toHaveAttribute("aria-sort", "ascending");
    await userEvent.click(sort);
    expect(names(table)).toEqual(["C", "B", "A"]);
    await userEvent.click(sort);
    expect(table.querySelector("[aria-sort]")).toBeNull();
  });

  it("narrows by the advanced filter, says how many are left, and clears", async () => {
    fakeTasks([task("a", "Viết báo cáo", { priority: "high" }), task("b", "Họp"), task("c", "Báo giá", { status: "done" })]);
    render(<TasksPage />);
    const table = await screen.findByRole("table", { name: "Bảng task" });
    await userEvent.click(screen.getByRole("button", { name: "Bộ lọc nâng cao" }));
    const dialog = await screen.findByRole("dialog", { name: "Bộ lọc nâng cao" });
    await userEvent.type(within(dialog).getByRole("textbox", { name: "Task name chứa" }), "báo");
    expect(within(dialog).getByRole("status")).toHaveTextContent("Có 2 / 3 task");
    await userEvent.click(within(dialog).getByRole("checkbox", { name: "Chưa thực hiện (chưa xong)" }));
    expect(within(dialog).getByRole("status")).toHaveTextContent("Có 1 / 3 task");
    await userEvent.click(within(dialog).getByRole("button", { name: "Xong" }));
    expect(names(table)).toEqual(["Viết báo cáo"]);
    expect(screen.getByRole("button", { name: "Bộ lọc nâng cao (2)" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Bộ lọc nâng cao (2)" }));
    await userEvent.click(await screen.findByRole("button", { name: "Xóa bộ lọc" }));
    await userEvent.click(screen.getByRole("button", { name: "Xong" }));
    expect(names(table)).toHaveLength(3);
  });

  it("offers to clear a filter that leaves nothing", async () => {
    fakeTasks([task("a", "A")]);
    render(<TasksPage />);
    await screen.findByRole("table", { name: "Bảng task" });
    await userEvent.click(screen.getByRole("button", { name: "Bộ lọc nâng cao" }));
    const dialog = await screen.findByRole("dialog", { name: "Bộ lọc nâng cao" });
    await userEvent.type(within(dialog).getByRole("textbox", { name: "Task name chứa" }), "zzz");
    await userEvent.click(within(dialog).getByRole("button", { name: "Xong" }));
    expect(await screen.findByText("Không có task nào khớp bộ lọc.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Xóa bộ lọc" }));
    expect(await screen.findByRole("table", { name: "Bảng task" })).toBeInTheDocument();
  });
});

describe("TasksPage on a phone", () => {
  it("does not clear a stored date because it was left half typed", async () => {
    phone();
    const { patches } = fakeTasks([task("a", "A", { due: { date: "2026-04-25", time: null } })]);
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("button", { name: /A.*Not started/ }));
    const due = screen.getByLabelText("Due date");
    fireEvent.change(due, { target: { value: "" } });
    // jsdom never reports half-typed input, so say it the way a browser would.
    Object.defineProperty(due, "validity", { value: { badInput: true } });
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Ngày giờ chưa nhập đủ");
    expect(patches).toEqual([]);
  });

  it("keeps the dialog and the typed text when a delete cannot be sent", async () => {
    phone();
    fakeTasks([task("a", "A")]);
    const backend = globalThis.fetch;
    vi.stubGlobal("fetch", (url: string, init?: RequestInit) =>
      init?.method === "DELETE" ? Promise.reject(new TypeError("offline")) : backend(url, init),
    );
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("button", { name: /A.*Not started/ }));
    await userEvent.type(screen.getByLabelText("Task name"), " nữa");
    await userEvent.click(screen.getByRole("button", { name: "Xóa A" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa A" }));
    await screen.findByRole("button", { name: "Xóa A" });
    expect(screen.getByLabelText("Task name")).toHaveValue("A nữa");
  });

  it("shows cards and edits every column in a dialog, sending only what changed", async () => {
    phone();
    const { patches } = fakeTasks([task("a", "A", { priority: "high", due: { date: "2026-04-25", time: null } })]);
    render(<TasksPage />);
    const card = await screen.findByRole("button", { name: /A.*Not started.*High.*Hạn 25\/04\/2026/ });
    expect(screen.queryByRole("table")).toBeNull();
    await userEvent.click(card);
    const form = screen.getByRole("form", { name: "Sửa task" });
    for (const label of ["Task name", "Status", "Tags", "Start date", "Due date", "Priority", "Task type", "Description", "Effort level"]) {
      expect(within(form).getByLabelText(label)).toBeInTheDocument();
    }
    await userEvent.selectOptions(within(form).getByLabelText("Effort level"), "small");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(screen.queryByRole("form")).toBeNull());
    expect(patches).toEqual([{ effort: "small" }]);
  });

  it("creates and opens a task, which stays when closed, and deletes it after asking", async () => {
    phone();
    const { current } = fakeTasks();
    render(<TasksPage />);
    await userEvent.click((await screen.findAllByRole("button", { name: "New" }))[0]);
    const form = await screen.findByRole("form", { name: "Sửa task" });
    await userEvent.click(within(form).getByRole("button", { name: "Hủy" }));
    await userEvent.click(await screen.findByRole("button", { name: /Chưa đặt tên/ }));
    await userEvent.click(screen.getByRole("button", { name: "Xóa (Chưa đặt tên)" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa (Chưa đặt tên)" }));
    expect(await screen.findByText(/Chưa có task nào/)).toBeInTheDocument();
    expect(current()).toEqual([]);
  });

  it("keeps the dialog and shows why a save was refused", async () => {
    phone();
    fakeTasks([task("a", "A")], { refuse: { field: "start", detail: "Hãy chọn ngày" } });
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("button", { name: /A.*Not started/ }));
    fireEvent.change(screen.getByLabelText("Giờ bắt đầu"), { target: { value: "09:00" } });
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Hãy chọn ngày");
    expect(screen.getByLabelText("Start date")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByRole("form", { name: "Sửa task" })).toBeInTheDocument();
  });
});

describe("a task asked for from elsewhere", () => {
  afterEach(() => window.history.replaceState({}, "", "/"));

  it("opens with every column, and closing it forgets the address", async () => {
    window.history.replaceState({}, "", "/tasks?task=b");
    fakeTasks([task("a", "Một"), task("b", "Hai")]);
    render(<TasksPage openId="b" />);
    const form = await screen.findByRole("form", { name: "Sửa task" });
    expect(within(form).getByRole("textbox", { name: "Task name" })).toHaveValue("Hai");
    await userEvent.click(within(form).getByRole("button", { name: "Hủy" }));
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(window.location.search).toBe("");
  });

  it("says so when that task is gone", async () => {
    fakeTasks([task("a", "Một")]);
    render(<TasksPage openId="zzz" />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Task này không còn nữa");
    expect(screen.queryByRole("dialog")).toBeNull();
  });
});

describe("TasksPage after a change made elsewhere", () => {
  it("loads again and keeps the task that is open", async () => {
    const backend = fakeTasks([task("t1", "Báo cáo")]);
    phone();
    const { rerender } = render(<TasksPage openId="t1" dataVersion={0} />);
    await screen.findByRole("dialog", { name: "Sửa task" });

    backend.current().push(task("t2", "Việc mới từ chat"));
    rerender(<TasksPage openId="t1" dataVersion={1} />);

    expect(await screen.findByText("Việc mới từ chat")).toBeInTheDocument();
    expect(screen.getByRole("dialog", { name: "Sửa task" })).toBeInTheDocument();
  });
});
