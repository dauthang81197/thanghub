import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Column, Kind, Option, Task } from "./api";
import { TasksPage } from "./TasksPage";

const column = (id: string, name: string, kind: Kind): Column => ({ id, name, kind, position: 1 });
const task = (id: string, extra: Partial<Task> = {}): Task => ({
  id, title: id, description: null, status: "todo", priority: null, effort: null, type: null, tags: [], start: null, due: null,
  values: {}, createdAt: "2026-12-01T00:00:00Z", ...extra,
});
const SEVEN = [
  column("txt", "Người làm", "text"), column("num", "Điểm", "number"), column("one", "Khu vực", "select"),
  column("many", "Nhãn", "multi"), column("day", "Ngày họp", "date"), column("chk", "Duyệt", "checkbox"), column("url", "Tài liệu", "link"),
];

type Seed = { tasks?: Task[]; columns?: Column[]; hidden?: string[]; offline?: boolean; refuse?: { status: number; field: string; detail: string } };

/** A small in-memory backend for tasks and their added columns. */
function fake({ tasks = [task("A")], columns = [], hidden = [], offline, refuse }: Seed = {}) {
  const state = { tasks, columns, hidden, refuse, offline };
  const options: Option[] = [
    { id: "todo", property: "status", name: "Not started", color: "gray", position: 1, done: false },
    { id: "n", property: "one", name: "Bắc", color: "blue", position: 1, done: false },
  ];
  const sent: string[] = [];
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    const path = url.replace("/api/v1/task/", "");
    const [what, id, sub] = path.split("/");
    if (method === "GET" && path === "tasks") return respond(state.tasks);
    if (method === "GET" && path === "options") return respond(options);
    if (method === "GET" && path === "default-tags") return respond([]);
    if (method === "GET" && path === "columns") return respond({ columns: state.columns, hidden: state.hidden });
    if (sub === "usage") return respond({ tasks: state.tasks.filter((t) => t.values[id] !== undefined).length });
    if (state.offline) throw new TypeError("offline");
    sent.push(`${method} ${path} ${init?.body ?? ""}`.trim());
    if (state.refuse) return respond({ detail: state.refuse.detail, field: state.refuse.field }, state.refuse.status);
    if (what === "hidden") {
      state.hidden = body.hidden ? [...state.hidden, id] : state.hidden.filter((k) => k !== id);
      return new Response(null, { status: 204 });
    }
    if (what === "columns") {
      if (method === "POST") {
        const made = column(`c${state.columns.length}`, body.name.trim(), body.kind);
        state.columns = [...state.columns, made];
        return respond(made, 201);
      }
      if (method === "DELETE") {
        state.columns = state.columns.filter((c) => c.id !== id);
        return new Response(null, { status: 204 });
      }
      state.columns = state.columns.map((c) => (c.id === id ? { ...c, name: body.name } : c));
      return respond(state.columns.find((c) => c.id === id));
    }
    if (what === "options") {
      const made = { id: `o${options.length}`, property: body.property, name: body.name, color: "pink", position: 9, done: false };
      options.push(made);
      return respond(made, 201);
    }
    state.tasks = state.tasks.map((t) => (t.id === id ? { ...t, ...body, values: { ...t.values, ...body.values } } : t));
    return respond(state.tasks.find((t) => t.id === id));
  }));
  return { state, sent };
}

const phone = () => vi.stubGlobal("matchMedia", () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));
afterEach(() => vi.unstubAllGlobals());

const press = (name: string) => userEvent.click(screen.getByRole("button", { name }));
const find = (name: string) => screen.findByRole("button", { name });
const heads = () => within(screen.getByRole("table", { hidden: true })).getAllByRole("columnheader", { hidden: true }).map((h) => h.textContent);
const openList = async () => {
  await userEvent.click(await find("Cột"));
  return screen.getByRole("dialog", { name: "Cột" });
};

describe("added columns", () => {
  it("adds a column of one of seven kinds at the end, even before any task", async () => {
    const { sent } = fake({ tasks: [] });
    render(<TasksPage />);
    await openList();
    expect(within(screen.getByRole("combobox", { name: "Kiểu" })).getAllByRole("option").map((o) => o.textContent)).toEqual(
      ["Chữ", "Số", "Chọn một", "Chọn nhiều", "Ngày giờ", "Checkbox", "Link"]);
    await userEvent.type(screen.getByRole("textbox", { name: "Tên cột mới" }), "Người làm");
    await userEvent.selectOptions(screen.getByRole("combobox", { name: "Kiểu" }), "number");
    await press("Thêm cột");
    expect(await find("Người làm")).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Tên cột mới" })).toHaveValue("");
    expect(sent).toEqual(['POST columns {"name":"Người làm","kind":"number"}']);
  });

  it("says why a name is refused, under the name", async () => {
    fake({ refuse: { status: 400, field: "name", detail: 'Đã có cột tên "Status"' } });
    render(<TasksPage />);
    await openList();
    await userEvent.type(screen.getByRole("textbox", { name: "Tên cột mới" }), "Status");
    await press("Thêm cột");
    expect(await screen.findByRole("alert")).toHaveTextContent('Đã có cột tên "Status"');
    expect(screen.getByRole("textbox", { name: "Tên cột mới" })).toHaveAttribute("aria-invalid", "true");
  });

  it("edits text, number and checkbox in the row", async () => {
    const { sent } = fake({ columns: SEVEN, tasks: [task("A", { values: { num: "-12.5" } })] });
    render(<TasksPage />);
    expect(await find("Điểm của A")).toHaveTextContent("-12,5");
    expect(heads().slice(9, 16)).toEqual(SEVEN.map((c) => c.name));
    await press("Người làm của A");
    await userEvent.type(screen.getByRole("textbox"), "Lan{Enter}");
    await press("Điểm của A");
    await userEvent.type(screen.getByRole("textbox"), "{Control>}a{/Control}3,25{Enter}");
    await userEvent.click(screen.getByRole("checkbox", { name: "Duyệt của A" }));
    await waitFor(() => expect(sent).toHaveLength(3));
    expect(sent[0]).toBe('PATCH tasks/A {"values":{"txt":"Lan"}}');
    expect(sent[2]).toBe('PATCH tasks/A {"values":{"chk":true}}');
    expect(screen.getByRole("checkbox", { name: "Duyệt của A" })).toBeChecked();
    expect(screen.getByRole("button", { name: "Người làm của A" })).toHaveTextContent("Lan");
  });

  it("keeps two added cells changed before either answer", async () => {
    fake({ columns: SEVEN });
    render(<TasksPage />);
    await userEvent.click(await screen.findByRole("checkbox", { name: "Duyệt của A" }));
    await press("Người làm của A");
    await userEvent.type(screen.getByRole("textbox"), "Lan{Enter}");
    await waitFor(() => expect(screen.getByRole("button", { name: "Người làm của A" })).toHaveTextContent("Lan"));
    expect(screen.getByRole("checkbox", { name: "Duyệt của A" })).toBeChecked();
  });

  it("shows a date like Due date and opens a link in a new tab, still editable", async () => {
    const { sent } = fake({ columns: SEVEN, tasks: [task("A", { values: { day: { date: "2026-12-05", time: "09:00" }, url: "https://example.com/x" } })] });
    render(<TasksPage />);
    expect(await find("Ngày họp của A")).toHaveTextContent("05/12/2026 09:00");
    const link = screen.getByRole("link", { name: "https://example.com/x" });
    expect(link).toHaveAttribute("target", "_blank");
    expect(link).toHaveAttribute("rel", "noreferrer");
    await press("Tài liệu của A");
    await userEvent.type(screen.getByRole("textbox"), "y{Enter}");
    await waitFor(() => expect(sent).toEqual(['PATCH tasks/A {"values":{"url":"https://example.com/xy"}}']));
  });

  it("puts a refused cell back and says why", async () => {
    fake({ columns: SEVEN, refuse: { status: 400, field: "values.url", detail: "Link phải bắt đầu bằng http:// hoặc https://" } });
    render(<TasksPage />);
    await userEvent.click(await find("Tài liệu của A"));
    await userEvent.type(screen.getByRole("textbox"), "abc{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Link phải bắt đầu");
    expect(screen.queryByRole("link", { name: "abc" })).toBeNull();
  });

  it("creates a value of an added choice column in the cell and edits its list from the heading", async () => {
    const { sent } = fake({ columns: SEVEN });
    render(<TasksPage />);
    await userEvent.click(await find("Khu vực của A"));
    await userEvent.type(screen.getByRole("combobox"), "Nam");
    await userEvent.click(await screen.findByRole("option", { name: 'Tạo "Nam"' }));
    await waitFor(() => expect(sent).toEqual(['POST options {"property":"one","name":"Nam"}', 'PATCH tasks/A {"values":{"one":"o2"}}']));
    await press("Khu vực");
    const values = screen.getByRole("list", { name: "Các giá trị" });
    expect(within(values).getAllByRole("listitem").map((li) => li.getAttribute("aria-label"))).toEqual(["Bắc", "Nam"]);
    expect(within(values).queryByRole("checkbox")).toBeNull();
  });

  it("renames an added column from its heading; a built-in one has no rename or delete", async () => {
    const { sent } = fake({ columns: SEVEN, tasks: [task("A", { values: { txt: "Lan" } })] });
    render(<TasksPage />);
    await userEvent.click(await find("Priority"));
    expect(screen.queryByRole("button", { name: "Xóa cột" })).toBeNull();
    expect(screen.queryByRole("textbox", { name: "Tên cột" })).toBeNull();
    await press("Đóng");
    await press("Người làm");
    const name = screen.getByRole("textbox", { name: "Tên cột" });
    await userEvent.clear(name);
    await userEvent.type(name, "Phụ trách{Enter}");
    expect(await screen.findByRole("dialog", { name: "Cột Phụ trách" })).toBeInTheDocument();
    expect(sent).toEqual(['PATCH columns/txt {"name":"Phụ trách"}']);
    await press("Đóng");
    expect(screen.getByRole("button", { name: "Phụ trách của A" })).toHaveTextContent("Lan");
  });

  it("deletes an added column only after saying how many tasks hold something", async () => {
    const { sent } = fake({ columns: SEVEN, tasks: [task("A", { values: { txt: "1" } }), task("B", { values: { txt: "2" } }), task("C", { values: { txt: "3" } })] });
    render(<TasksPage />);
    await userEvent.click(await find("Người làm"));
    await press("Xóa cột");
    expect(await screen.findByText('Xóa cột "Người làm"? 3 task đang có giá trị. Không khôi phục được.')).toBeInTheDocument();
    await press("Hủy");
    expect(sent).toEqual([]);
    await press("Xóa cột");
    await waitFor(() => expect(screen.getByRole("button", { name: "Xác nhận xóa cột Người làm" })).toBeEnabled());
    await press("Xác nhận xóa cột Người làm");
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(heads()).not.toContain("Người làm");
    expect(sent).toEqual(["DELETE columns/txt"]);
  });

  it("hides any column but the title and brings it back to its place", async () => {
    const { sent } = fake({ columns: SEVEN, tasks: [task("A", { values: { txt: "Lan" } })] });
    render(<TasksPage />);
    await userEvent.click(await find("Status"));
    await press("Ẩn cột");
    expect(await find("Hiện cột")).toBeInTheDocument();
    await press("Đóng");
    expect(heads()).not.toContain("Status");
    expect(screen.queryByRole("button", { name: "Status của A" })).toBeNull();
    const list = await openList();
    expect(within(list).queryByRole("checkbox", { name: "Hiện cột Task name" })).toBeNull();
    await userEvent.click(within(list).getByRole("checkbox", { name: "Hiện cột Người làm" }));
    await waitFor(() => expect(heads()).not.toContain("Người làm"));
    await userEvent.click(within(list).getByRole("checkbox", { name: "Hiện cột Status" }));
    await waitFor(() => expect(heads()[1]).toBe("Status"));
    await userEvent.click(within(list).getByRole("checkbox", { name: "Hiện cột Người làm" }));
    await waitFor(() => expect(heads()[9]).toBe("Người làm"));
    expect(screen.getByRole("button", { name: "Người làm của A", hidden: true })).toHaveTextContent("Lan");
    expect(sent).toEqual([
      'PUT hidden/status {"hidden":true}', 'PUT hidden/txt {"hidden":true}', 'PUT hidden/status {"hidden":false}', 'PUT hidden/txt {"hidden":false}',
    ]);
  });

  it("on a phone leaves hidden columns out of the card and the form, and enters added ones in the form", async () => {
    phone();
    const { sent } = fake({
      columns: SEVEN,
      hidden: ["status", "description", "url"],
      tasks: [task("A", { values: { txt: "Lan", num: "2.5" } })],
    });
    render(<TasksPage />);
    const card = await screen.findByRole("button", { name: /^A/ });
    expect(card).not.toHaveTextContent("Not started");
    expect(card).not.toHaveTextContent("Lan");
    await userEvent.click(card);
    const form = within(screen.getByRole("form", { name: "Sửa task" }));
    expect(form.queryByRole("combobox", { name: "Status" })).toBeNull();
    expect(form.queryByRole("textbox", { name: "Description" })).toBeNull();
    expect(form.queryByRole("textbox", { name: "Tài liệu" })).toBeNull();
    expect(form.getByRole("textbox", { name: "Điểm" })).toHaveValue("2,5");
    await userEvent.clear(form.getByRole("textbox", { name: "Người làm" }));
    await userEvent.click(form.getByRole("checkbox", { name: "Duyệt" }));
    await userEvent.type(form.getByLabelText("Ngày họp"), "2026-12-09");
    await userEvent.click(form.getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(sent).toEqual(['PATCH tasks/A {"values":{"txt":null,"day":{"date":"2026-12-09","time":null},"chk":true}}']));
  });

  it("on a phone does everything from the Cột button", async () => {
    phone();
    const { sent } = fake({ columns: SEVEN });
    render(<TasksPage />);
    const list = await openList();
    await userEvent.click(within(list).getByRole("button", { name: "Điểm" }));
    for (const name of ["Ẩn cột", "Đổi tên", "Xóa cột", "Cột khác"]) expect(screen.getByRole("button", { name })).toBeInTheDocument();
    await press("Cột khác");
    await userEvent.type(screen.getByRole("textbox", { name: "Tên cột mới" }), "Mới{Enter}");
    await waitFor(() => expect(sent).toEqual(['POST columns {"name":"Mới","kind":"text"}']));
  });

  it("says a column deleted elsewhere is gone and reads again", async () => {
    const server = fake({ columns: SEVEN });
    render(<TasksPage />);
    await userEvent.click(await find("Người làm của A"));
    server.state.columns = SEVEN.slice(1);
    server.state.refuse = { status: 409, field: "column", detail: "Cột này không còn nữa" };
    await userEvent.type(screen.getByRole("textbox"), "Lan{Enter}");
    expect(await screen.findByRole("alert")).toHaveTextContent("Cột này không còn nữa");
    await waitFor(() => expect(heads()).not.toContain("Người làm"));
  });

  it("reads again when a value is created for a column deleted elsewhere", async () => {
    const server = fake({ columns: SEVEN });
    render(<TasksPage />);
    await userEvent.click(await find("Khu vực của A"));
    server.state.columns = SEVEN.filter((c) => c.id !== "one");
    server.state.refuse = { status: 409, field: "column", detail: "Cột này không còn nữa" };
    await userEvent.type(screen.getByRole("combobox"), "Nam");
    await userEvent.click(await screen.findByRole("option", { name: 'Tạo "Nam"' }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Cột này không còn nữa");
    await waitFor(() => expect(heads()).not.toContain("Khu vực"));
  });

  it("says why a change cannot be sent and keeps what is stored", async () => {
    fake({ columns: SEVEN, offline: true });
    render(<TasksPage />);
    await userEvent.click(await find("Status"));
    await press("Ẩn cột");
    expect(await screen.findByRole("alert")).toHaveTextContent("Không gửi được thay đổi");
    expect(screen.getByRole("button", { name: "Ẩn cột" })).toBeInTheDocument();
  });

  it("draws 500 tasks with ten added columns in under three seconds", async () => {
    const columns = Array.from({ length: 10 }, (_, i) => column(`c${i}`, `C${i}`, "text"));
    const values = Object.fromEntries(columns.map((c) => [c.id, "x"]));
    fake({ columns, tasks: Array.from({ length: 500 }, (_, i) => task(`t${i}`, { values })) });
    const began = performance.now();
    render(<TasksPage />);
    await screen.findByRole("table");
    expect(performance.now() - began).toBeLessThan(3000);
  }, 20000);
});
