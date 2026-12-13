import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Option, Property, Task } from "./api";
import { TasksPage } from "./TasksPage";

const option = (id: string, property: Property, name: string, done = false): Option => ({ id, property, name, color: "gray", position: 1, done });
const task = (id: string, extra: Partial<Task> = {}): Task => ({
  id, title: id, description: null, status: "todo", priority: null, effort: null, type: null, tags: [], start: null, due: null, values: {},
  createdAt: "2026-12-01T00:00:00Z", ...extra,
});

/** A small in-memory backend for tasks and the values of their columns. */
function fake(tasks: Task[] = [task("A")], opts: { offline?: boolean; gone?: boolean } = {}) {
  let options = [option("todo", "status", "Not started"), option("done", "status", "Done", true), option("high", "priority", "High"), option("low", "priority", "Low"), option("be", "tags", "BE")];
  const sent: string[] = [];
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const uses = (id: string) => tasks.filter((t) => t.status === id || t.priority === id || t.tags.includes(id)).length;
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    const { pathname, search, searchParams } = new URL(url, "http://localhost");
    if (method === "GET" && pathname === "/api/v1/task/tasks") return respond(tasks);
    if (method === "GET" && pathname === "/api/v1/task/options") return respond(options);
    if (method === "GET" && pathname === "/api/v1/task/default-tags") return respond([]);
    if (method === "GET" && pathname === "/api/v1/task/columns") return respond({ columns: [], hidden: [] });
    if (opts.offline && method !== "GET") throw new TypeError("offline");
    sent.push(`${method} ${pathname.replace("/api/v1/task/", "")}${search} ${init?.body ?? ""}`.trim());
    if (method === "POST" && pathname === "/api/v1/task/tasks") {
      const made = task("new", { status: options.find((o) => o.property === "status")!.id });
      tasks = [...tasks, made];
      return respond(made, 201);
    }
    if (method === "POST") {
      const found = options.find((o) => o.property === body.property && o.name.toLowerCase() === body.name.trim().toLowerCase());
      if (found) return respond(found);
      const made = option(`n${options.length}`, body.property, body.name.trim());
      options = [...options, made];
      return respond(made, 201);
    }
    const id = pathname.split("/")[5];
    if (opts.gone) {
      options = options.filter((o) => o.id !== id);
      return respond({ detail: "Giá trị này không còn nữa" }, 404);
    }
    const target = options.find((o) => o.id === id)!;
    if (pathname.endsWith("/usage")) return respond({ tasks: uses(id) });
    if (method === "DELETE") {
      const to = searchParams.get("replacement");
      if (!to && uses(id)) return respond({ detail: `Có ${uses(id)} task đang dùng giá trị này`, field: "replacement" }, 409);
      const next = to === "none" ? null : to;
      tasks = tasks.map((t) => ({ ...t, status: t.status === id ? next! : t.status, priority: t.priority === id ? next : t.priority }));
      options = options.filter((o) => o.id !== id);
      return new Response(null, { status: 204 });
    }
    if (body.name && options.some((o) => o !== target && o.property === target.property && o.name.toLowerCase() === body.name.toLowerCase())) {
      return respond({ detail: `"${body.name}" đã có trong cột này`, field: "name" }, 400);
    }
    if (body.move) {
      const column = options.filter((o) => o.property === target.property);
      const from = column.indexOf(target);
      const to = from + (body.move === "up" ? -1 : 1);
      [column[from], column[to]] = [column[to], column[from]];
      options = [...column, ...options.filter((o) => o.property !== target.property)];
    } else {
      options = options.map((o) => (o.id === id ? { ...o, ...body } : o));
    }
    return respond(options.find((o) => o.id === id));
  }));
  return { sent };
}

afterEach(() => vi.unstubAllGlobals());

async function open(column: string) {
  render(<TasksPage />);
  await userEvent.click(await screen.findByRole("button", { name: column }));
  return screen.getByRole("dialog", { name: `Cột ${column}` });
}
const row = (name: string) => within(screen.getByRole("listitem", { name }));
const names = () => within(screen.getByRole("list", { name: "Các giá trị" })).getAllByRole("listitem").map((li) => li.getAttribute("aria-label"));

describe("values of a column", () => {
  it("opens from the heading of a column, listing the values of a choice one", async () => {
    fake();
    const dialog = await open("Priority");
    expect(names()).toEqual(["High", "Low"]);
    for (const label of ["Tên của High", "Màu của High", "Chuyển High lên", "Chuyển High xuống", "Xóa giá trị High"]) {
      expect(within(dialog).getByLabelText(label)).toBeInTheDocument();
    }
    await userEvent.click(within(dialog).getByRole("button", { name: "Đóng" }));
    await userEvent.click(screen.getByRole("button", { name: "Description" }));
    expect(screen.queryByRole("list", { name: "Các giá trị" })).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "Đóng" }));
    expect(screen.queryByRole("button", { name: "Task name" })).toBeNull();
    for (const c of ["Status", "Tags", "Task type", "Effort level"]) expect(screen.getByRole("button", { name: c })).toBeInTheDocument();
  });

  it("adds a value, and says when the name is there already or blank", async () => {
    fake();
    await open("Priority");
    const add = screen.getByRole("textbox", { name: "Thêm giá trị" });
    await userEvent.type(add, "Urgent{Enter}");
    await waitFor(() => expect(names()).toEqual(["High", "Low", "Urgent"]));
    expect(add).toHaveValue("");
    await userEvent.type(add, "low{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent('"Low" đã có trong cột này');
    await userEvent.clear(add);
    await userEvent.type(add, "  {Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Tên không được để trống");
    expect(names()).toHaveLength(3);
  });

  it("renames and recolours, shows it on the tasks, and puts a refused name back", async () => {
    const { sent } = fake([task("A", { priority: "high" })]);
    await open("Priority");
    const field = screen.getByRole("textbox", { name: "Tên của High" });
    await userEvent.clear(field);
    await userEvent.type(field, "Gấp{Enter}");
    await userEvent.selectOptions(await screen.findByRole("combobox", { name: "Màu của Gấp" }), "pink");
    await userEvent.type(screen.getByRole("textbox", { name: "Tên của Gấp" }), "x{Escape}");
    expect(screen.getByRole("textbox", { name: "Tên của Gấp" })).toHaveValue("Gấp");
    const again = screen.getByRole("textbox", { name: "Tên của Gấp" });
    await userEvent.clear(again);
    await userEvent.type(again, "low{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent('"low" đã có trong cột này');
    await waitFor(() => expect(again).toHaveValue("Gấp"));
    expect(sent.filter((s) => s.startsWith("PATCH"))).toEqual([
      'PATCH options/high {"name":"Gấp"}',
      'PATCH options/high {"color":"pink"}',
      'PATCH options/high {"name":"low"}',
    ]);
    await userEvent.keyboard("{Escape}");
    expect(await screen.findByRole("button", { name: "Priority của A" })).toHaveTextContent("Gấp");
  });

  it("reorders, names the default status and marks several statuses done", async () => {
    const { sent } = fake();
    await open("Status");
    expect(row("Not started").getByText("Mặc định")).toBeInTheDocument();
    expect(row("Not started").getByRole("button", { name: "Chuyển Not started lên" })).toBeDisabled();
    await userEvent.click(row("Done").getByRole("button", { name: "Chuyển Done lên" }));
    await waitFor(() => expect(names()).toEqual(["Done", "Not started"]));
    expect(row("Done").getByText("Mặc định")).toBeInTheDocument();
    expect(row("Done").getByRole("checkbox", { name: "Done tính là xong" })).toBeChecked();
    await userEvent.click(row("Not started").getByRole("checkbox", { name: "Not started tính là xong" }));
    await waitFor(() => expect(row("Not started").getByRole("checkbox")).toBeChecked());
    await userEvent.click(row("Done").getByRole("checkbox"));
    await waitFor(() => expect(row("Done").getByRole("checkbox")).not.toBeChecked());
    expect(sent).toContain('PATCH options/done {"move":"up"}');
    await userEvent.click(screen.getByRole("button", { name: "Đóng" }));
    await userEvent.click(screen.getByRole("button", { name: "New" }));
    await waitFor(() => expect(screen.getAllByRole("button", { name: /^Status của/ })[0]).toHaveAccessibleDescription("Done"));
  });

  it("deletes an unused value after asking", async () => {
    const { sent } = fake();
    await open("Priority");
    await userEvent.click(row("Low").getByRole("button", { name: "Xóa giá trị Low" }));
    await userEvent.click(row("Low").getByRole("button", { name: "Hủy" }));
    expect(names()).toEqual(["High", "Low"]);
    await userEvent.click(row("Low").getByRole("button", { name: "Xóa giá trị Low" }));
    const confirm = row("Low").getByRole("button", { name: "Xác nhận xóa Low" });
    await waitFor(() => expect(confirm).toBeEnabled());
    expect(row("Low").queryByRole("combobox", { name: "Giá trị thay thế" })).toBeNull();
    await userEvent.click(confirm);
    await waitFor(() => expect(names()).toEqual(["High"]));
    expect(sent).toContain("DELETE options/low");
  });

  it("makes a used status choose another one", async () => {
    const { sent } = fake([task("A"), task("B"), task("C")]);
    await open("Status");
    await userEvent.click(row("Not started").getByRole("button", { name: "Xóa giá trị Not started" }));
    const choose = await screen.findByRole("combobox", { name: "Giá trị thay thế" });
    expect(screen.getByText("Có 3 task đang dùng. Chuyển sang:")).toBeInTheDocument();
    expect(within(choose).queryByRole("option", { name: "Để trống" })).toBeNull();
    const confirm = screen.getByRole("button", { name: "Xác nhận xóa Not started" });
    expect(confirm).toBeDisabled();
    await userEvent.selectOptions(choose, "done");
    await userEvent.click(confirm);
    await waitFor(() => expect(names()).toEqual(["Done"]));
    expect(sent).toContain("DELETE options/todo?replacement=done");
    expect(row("Done").getByText("Phải còn ít nhất một trạng thái.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Xóa giá trị Done" })).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "Đóng" }));
    expect(screen.getAllByRole("button", { name: /^Status của/ }).map((b) => b.textContent)).toEqual(["Done", "Done", "Done"]);
  });

  it("lets a column that may be empty be emptied", async () => {
    const { sent } = fake([task("A", { priority: "high" })]);
    await open("Priority");
    await userEvent.click(screen.getByRole("button", { name: "Xóa giá trị High" }));
    await userEvent.selectOptions(await screen.findByRole("combobox", { name: "Giá trị thay thế" }), "none");
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa High" }));
    await waitFor(() => expect(names()).toEqual(["Low"]));
    expect(sent).toContain("DELETE options/high?replacement=none");
    await userEvent.click(screen.getByRole("button", { name: "Đóng" }));
    expect(screen.getByRole("button", { name: "Priority của A" })).toHaveTextContent("");
  });

  it("saves a name left for another control, and does what that control asks", async () => {
    const { sent } = fake();
    await open("Priority");
    await userEvent.type(screen.getByRole("textbox", { name: "Tên của High" }), "er");
    await userEvent.click(screen.getByRole("button", { name: "Chuyển Low lên" }));
    await waitFor(() => expect(names()).toEqual(["Low", "Higher"]));
    expect(sent).toEqual(['PATCH options/high {"name":"Higher"}', 'PATCH options/low {"move":"up"}']);
  });

  it("asks before closing only while something typed is not sent", async () => {
    fake([task("A", { priority: "high" })]);
    await open("Priority");
    await userEvent.click(screen.getByRole("button", { name: "Xóa giá trị High" }));
    await screen.findByRole("combobox", { name: "Giá trị thay thế" });
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    await userEvent.type(screen.getByRole("textbox", { name: "Thêm giá trị" }), "dở");
    await userEvent.selectOptions(screen.getByRole("combobox", { name: "Màu của Low" }), "blue");
    await userEvent.keyboard("{Escape}");
    await userEvent.click(screen.getByRole("textbox", { name: "Thêm giá trị" }));
    expect(screen.getByText("Bỏ nội dung đang nhập?")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tiếp tục nhập" }));
    await userEvent.clear(screen.getByRole("textbox", { name: "Thêm giá trị" }));
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("drops a picked replacement that was deleted meanwhile", async () => {
    fake([task("A", { priority: "high" })]);
    await open("Priority");
    await userEvent.click(screen.getByRole("button", { name: "Xóa giá trị High" }));
    await userEvent.selectOptions(await screen.findByRole("combobox", { name: "Giá trị thay thế" }), "low");
    await userEvent.click(row("Low").getByRole("button", { name: "Xóa giá trị Low" }));
    await waitFor(() => expect(row("Low").getByRole("button", { name: "Xác nhận xóa Low" })).toBeEnabled());
    await userEvent.click(row("Low").getByRole("button", { name: "Xác nhận xóa Low" }));
    await waitFor(() => expect(names()).toEqual(["High"]));
    expect(screen.getByRole("button", { name: "Xác nhận xóa High" })).toBeDisabled();
  });

  it("says why when the value being renamed is gone", async () => {
    fake([task("A")], { gone: true });
    await open("Priority");
    await userEvent.type(screen.getByRole("textbox", { name: "Tên của Low" }), "x{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Giá trị này không còn nữa");
    await waitFor(() => expect(names()).toEqual(["High"]));
  });

  it("says why a change cannot be sent and keeps what is stored", async () => {
    fake([task("A")], { offline: true });
    await open("Status");
    await userEvent.click(row("Done").getByRole("checkbox"));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không gửi được thay đổi");
    expect(row("Done").getByRole("checkbox")).toBeChecked();
  });

  it("drops a value that was deleted elsewhere", async () => {
    fake([task("A")], { gone: true });
    await open("Priority");
    await userEvent.selectOptions(screen.getByRole("combobox", { name: "Màu của Low" }), "blue");
    expect(await screen.findByRole("alert")).toHaveTextContent("Giá trị này không còn nữa");
    await waitFor(() => expect(names()).toEqual(["High"]));
  });

  it("is reached on a phone from the Cột button, one column after another", async () => {
    vi.stubGlobal("matchMedia", () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));
    fake();
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Cột" }));
    await userEvent.click(screen.getByRole("button", { name: "Tags" }));
    expect(names()).toEqual(["BE"]);
    await userEvent.click(screen.getByRole("button", { name: "Xóa giá trị BE" }));
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    await userEvent.click(screen.getByRole("button", { name: "Cột khác" }));
    await userEvent.click(screen.getByRole("button", { name: "Status" }));
    expect(names()).toEqual(["Not started", "Done"]);
    // The pressed button is gone; the dialog takes the focus back a moment later.
    await waitFor(() => expect(document.activeElement).not.toBe(document.body));
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("can be reached before there is any task", async () => {
    fake([]);
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Cột" }));
    expect(screen.getByRole("dialog", { name: "Cột" })).toBeInTheDocument();
  });
});
