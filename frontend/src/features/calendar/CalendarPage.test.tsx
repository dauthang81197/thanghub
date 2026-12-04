import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { CalendarEvent } from "./api";
import { CalendarPage } from "./CalendarPage";
import type { CalendarTask, TaskSource } from "./tasks";

const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const event = (id: string, title: string, date: string, time: string, extra: Partial<CalendarEvent> = {}): CalendarEvent => ({
  id, title, date, time, startsAt: `${date}T${time}:00+07:00`, note: null, lead: 0, repeat: "none", startDate: date, ...extra,
});
const task = (id: string, title: string, date: string | null, extra: Partial<CalendarTask> = {}): CalendarTask => ({
  id, title, date, time: null, due: date !== null, done: false, ...extra,
});

/** Events behind fetch, answering by the range asked for, as the server does. */
function fakeEvents(seed: CalendarEvent[] = [], opts: { fail?: boolean; gone?: boolean; reject?: { field: string; detail: string } } = {}) {
  let events = [...seed];
  const calls: unknown[][] = [];
  const asked: string[] = [];
  const state = { fail: !!opts.fail };
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? "GET";
      if (method === "GET") {
        asked.push(url);
        if (state.fail) return respond({}, 500);
        const query = new URL(url, "http://x").searchParams;
        return respond(events.filter((e) => e.date >= query.get("from")! && e.date <= query.get("to")!));
      }
      const body = init?.body ? JSON.parse(String(init.body)) : null;
      calls.push([method, url, body]);
      if (opts.reject) return respond(opts.reject, 400);
      if (opts.gone) {
        events = [];
        return respond({ detail: "Sự kiện này không còn nữa" }, 404);
      }
      const id = url.split("/").pop()!;
      if (method === "DELETE") {
        events = events.filter((e) => e.id !== id);
        return new Response(null, { status: 204 });
      }
      const made = event(method === "POST" ? `n${calls.length}` : id, body.title, body.date, body.time, {
        lead: Number(body.lead), note: body.note || null, repeat: body.repeat,
      });
      events = method === "POST" ? [...events, made] : events.map((e) => (e.id === id ? made : e));
      return respond(made, method === "POST" ? 201 : 200);
    }),
  );
  return { calls, asked, state };
}

function fakeTasks(seed: CalendarTask[] = [], opts: { fail?: boolean; refuse?: boolean } = {}) {
  const tasks = [...seed];
  const created: string[][] = [];
  const state = { fail: !!opts.fail };
  const source: TaskSource = {
    list: async () => {
      if (state.fail) throw new Error("down");
      return [...tasks];
    },
    create: async (title, date) => {
      if (opts.refuse) throw new Error("down");
      created.push([title, date]);
      tasks.push(task(`n${created.length}`, title, date));
    },
  };
  return { source, created, state };
}

function show(source: TaskSource = fakeTasks().source) {
  const openTask = vi.fn();
  const view = render(<CalendarPage tasks={source} onOpenTask={openTask} />);
  return { openTask, ...view };
}

const phone = () => vi.stubGlobal("matchMedia", () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));
const grid = () => screen.findByRole("table");
const cell = (date: string) => document.querySelector<HTMLElement>(`td[data-date="${date}"]`)!;
const dayButton = (date: string) => cell(date).querySelector<HTMLButtonElement>("button")!;
const sum = () => screen.getByRole("group", { name: "Hôm nay" });

// "Today" is Thursday 10 December 2026 in Vietnam, while it is still the 9th in UTC.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date("2026-12-09T20:00:00Z"));
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  window.history.replaceState({}, "", "/");
});

describe("the month grid", () => {
  it("starts weeks on Monday, marks today, and moves between months", async () => {
    const { asked } = fakeEvents();
    show();
    const table = await grid();
    expect(within(table).getAllByRole("columnheader").map((h) => h.textContent)).toEqual(["T2", "T3", "T4", "T5", "T6", "T7", "CN"]);
    expect(screen.getByRole("heading", { name: "Tháng 12/2026" })).toBeInTheDocument();
    expect(cell("2026-12-10")).toHaveClass("today");
    expect(dayButton("2026-12-10")).toHaveAttribute("aria-current", "date");
    expect(table.querySelector("td")).toHaveAttribute("data-date", "2026-11-30");
    expect(asked).toContain("/api/v1/calendar/events?from=2026-11-30&to=2027-01-03");
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    expect(screen.getByRole("heading", { name: "Tháng 1/2027" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tháng trước" }));
    await userEvent.keyboard("{ArrowLeft}");
    expect(screen.getByRole("heading", { name: "Tháng 11/2026" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Hôm nay" }));
    expect(screen.getByRole("heading", { name: "Tháng 12/2026" })).toBeInTheDocument();
  });

  it("puts each time of an event on its day with its hour, in the month looked at", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00"), event("2", "Thi", "2027-01-20", "08:00"), event("3", "Đã học", "2026-10-05", "19:00")]);
    show();
    await grid();
    expect(await within(cell("2026-12-14")).findByRole("button", { name: "Sự kiện 09:00 Họp" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    expect(await within(cell("2027-01-20")).findByRole("button", { name: "Sự kiện 08:00 Thi" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Sự kiện 09:00 Họp" })).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "Hôm nay" }));
    await userEvent.click(screen.getByRole("button", { name: "Tháng trước" }));
    await userEvent.click(screen.getByRole("button", { name: "Tháng trước" }));
    expect(await within(cell("2026-10-05")).findByRole("button", { name: "Sự kiện 19:00 Đã học" })).toBeInTheDocument();
  });

  it("shows tasks on their date, struck through when done, and leaves undated ones out", async () => {
    fakeEvents();
    show(fakeTasks([
      task("a", "Nộp báo cáo", "2026-12-15", { time: "17:00" }),
      task("b", "Bắt đầu học", "2026-12-16", { due: false }),
      task("c", "Không ngày", null),
      task("d", "Mua vé", "2026-12-17", { done: true }),
      task("e", "", "2026-12-18"),
    ]).source);
    expect(await screen.findByRole("button", { name: "Task 17:00 Nộp báo cáo" })).toBeInTheDocument();
    expect(within(cell("2026-12-16")).getByRole("button", { name: "Task Bắt đầu học" })).toBeInTheDocument();
    expect(screen.queryByText("Không ngày")).toBeNull();
    const done = screen.getByRole("button", { name: "Task Mua vé, đã xong" });
    expect(done).toHaveClass("cal-done");
    expect(done).toHaveTextContent("☑");
    expect(screen.getByRole("button", { name: "Task (Chưa đặt tên)" })).toHaveTextContent("☐");
  });

  it("counts what a day cannot show and lists all of it", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    show(fakeTasks(["a", "b", "c", "d"].map((x) => task(x, `Việc ${x}`, "2026-12-14"))).source);
    await userEvent.click(await screen.findByRole("button", { name: "+2 việc nữa" }));
    const list = within(screen.getByRole("dialog")).getByRole("list");
    expect(within(list).getAllByRole("listitem")).toHaveLength(5);
  });

  it("orders a day: no time first, then by time, finished tasks last", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    show(fakeTasks([task("a", "Đã xong", "2026-12-14", { done: true }), task("b", "Chiều", "2026-12-14", { time: "15:00" }), task("c", "Cả ngày", "2026-12-14")]).source);
    await screen.findByRole("button", { name: "Sự kiện 09:00 Họp" });
    await userEvent.click(dayButton("2026-12-14"));
    const names = within(screen.getByRole("dialog")).getAllByRole("listitem").map((x) => x.querySelector(".cal-name")!.textContent);
    expect(names).toEqual(["Cả ngày", "Họp", "Chiều", "Đã xong"]);
  });

  it("sends a pressed task to the Task module", async () => {
    fakeEvents();
    const { openTask } = show(fakeTasks([task("a", "Nộp", "2026-12-15")]).source);
    await userEvent.click(await screen.findByRole("button", { name: "Task Nộp" }));
    expect(openTask).toHaveBeenCalledWith("a");
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("comes back to the month that was looked at", async () => {
    fakeEvents();
    const first = show();
    await grid();
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    first.unmount();
    show();
    expect(await screen.findByRole("heading", { name: "Tháng 1/2027" })).toBeInTheDocument();
  });

  it("shows 500 tasks and 200 events in under three seconds", async () => {
    fakeEvents(Array.from({ length: 200 }, (_, i) => event(`e${i}`, `E${i}`, `2026-12-${String(1 + (i % 28)).padStart(2, "0")}`, "09:00")));
    const began = performance.now();
    show(fakeTasks(Array.from({ length: 500 }, (_, i) => task(`t${i}`, `T${i}`, `2026-12-${String(1 + (i % 28)).padStart(2, "0")}`))).source);
    expect((await screen.findAllByText(/việc nữa/)).length).toBe(28);
    expect(performance.now() - began).toBeLessThan(3000);
    const turned = performance.now();
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    await screen.findByRole("heading", { name: "Tháng 1/2027" });
    expect(performance.now() - turned).toBeLessThan(3000);
  });
});

describe("today at a glance", () => {
  const events = [event("1", "A", "2026-12-10", "08:00"), event("2", "B", "2026-12-10", "20:00")];
  const tasks = [
    ...["a", "b", "c"].map((x) => task(x, `Nay ${x}`, "2026-12-10")),
    task("done", "Xong rồi", "2026-12-10", { done: true }),
    ...["1", "2", "3", "4"].map((x) => task(`q${x}`, `Trễ ${x}`, `2026-11-0${x}`)),
    task("s", "Chỉ bắt đầu", "2026-12-01", { due: false }),
    task("old", "Cũ đã xong", "2026-11-01", { done: true }),
  ];

  it("counts today's events, open tasks due today and overdue ones, whatever month is shown", async () => {
    fakeEvents(events);
    const { openTask } = show(fakeTasks(tasks).source);
    await waitFor(() => expect(sum()).toHaveTextContent("2 sự kiện"));
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    expect(sum()).toHaveTextContent(/2 sự kiện.*3 task đến hạn.*4 task quá hạn/);
    await userEvent.click(within(sum()).getByRole("button", { name: "4 task quá hạn" }));
    const list = within(screen.getByRole("dialog", { name: "Task quá hạn" })).getAllByRole("listitem");
    expect(list).toHaveLength(4);
    await userEvent.click(within(list[0]).getByRole("button", { name: "Task Trễ 1, 01/11/2026" }));
    expect(openTask).toHaveBeenCalledWith("q1");
  });

  it("lists the tasks due today", async () => {
    fakeEvents();
    show(fakeTasks(tasks).source);
    await userEvent.click(await screen.findByRole("button", { name: "3 task đến hạn" }));
    expect(within(screen.getByRole("dialog")).getAllByRole("listitem")).toHaveLength(3);
  });
});

describe("making things from a day", () => {
  it("adds an event on the day that was pressed", async () => {
    const { calls } = fakeEvents();
    show();
    await grid();
    await userEvent.click(cell("2026-12-22"));
    const day = screen.getByRole("dialog", { name: /22\/12\/2026/ });
    expect(within(day).getByText("Chưa có việc nào.")).toBeInTheDocument();
    await userEvent.click(within(day).getByRole("button", { name: "Thêm sự kiện" }));
    const form = screen.getByRole("form", { name: "Thêm sự kiện" });
    expect(within(form).getByLabelText("Ngày")).toHaveValue("2026-12-22");
    await userEvent.type(within(form).getByLabelText("Tên sự kiện"), "Khám răng");
    await userEvent.type(within(form).getByLabelText("Giờ"), "14:00");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sự kiện" }));
    expect(await screen.findByRole("button", { name: "Sự kiện 14:00 Khám răng" })).toBeInTheDocument();
    expect(calls[0][2]).toMatchObject({ date: "2026-12-22", lead: "10", repeat: "none" });
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("adds a task due that day, even without a name", async () => {
    fakeEvents();
    const { source, created } = fakeTasks();
    show(source);
    await grid();
    await userEvent.click(dayButton("2026-12-23"));
    await userEvent.click(screen.getByRole("button", { name: "Thêm task" }));
    expect(screen.getByRole("textbox", { name: "Task name" })).toHaveFocus();
    await userEvent.click(screen.getByRole("button", { name: "Lưu task" }));
    expect(await within(cell("2026-12-23")).findByRole("button", { name: "Task (Chưa đặt tên)" })).toBeInTheDocument();
    expect(created).toEqual([["", "2026-12-23"]]);
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("keeps the dialog and says so when a task cannot be made", async () => {
    fakeEvents();
    show(fakeTasks([], { refuse: true }).source);
    await grid();
    await userEvent.click(dayButton("2026-12-23"));
    await userEvent.click(screen.getByRole("button", { name: "Thêm task" }));
    await userEvent.type(screen.getByRole("textbox", { name: "Task name" }), "x");
    await userEvent.click(screen.getByRole("button", { name: "Lưu task" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tạo được task");
    expect(screen.getByRole("textbox", { name: "Task name" })).toHaveValue("x");
  });

  it("starts the header button on today, and warns when nothing will remind", async () => {
    fakeEvents();
    show();
    await grid();
    await userEvent.click(screen.getByRole("button", { name: "Thêm sự kiện" }));
    const form = screen.getByRole("form", { name: "Thêm sự kiện" });
    const date = within(form).getByLabelText("Ngày");
    expect(date).toHaveValue("2026-12-10");
    await userEvent.clear(date);
    await userEvent.type(date, "2000-03-01");
    await userEvent.type(within(form).getByLabelText("Tên sự kiện"), "Đã học");
    await userEvent.type(within(form).getByLabelText("Giờ"), "08:00");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sự kiện" }));
    expect(await screen.findByRole("status")).toHaveTextContent(/không thuộc lưới đang xem.*sẽ không có nhắc/);
  });

  it("names the wrong field and keeps the dialog open", async () => {
    fakeEvents([], { reject: { field: "time", detail: "Giờ phải có dạng HH:mm" } });
    show();
    await grid();
    await userEvent.click(screen.getByRole("button", { name: "Thêm sự kiện" }));
    await userEvent.type(screen.getByLabelText("Tên sự kiện"), "x");
    await userEvent.click(screen.getByRole("button", { name: "Lưu sự kiện" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Giờ phải có dạng HH:mm");
    expect(screen.getByLabelText("Giờ")).toHaveFocus();
  });
});

describe("an event on the grid", () => {
  const series = event("1", "Lớp Java", "2026-12-17", "19:00", { lead: 30, note: "P2", repeat: "weekly", startDate: "2026-09-03" });

  async function openIt() {
    await userEvent.click(await screen.findByRole("button", { name: "Sự kiện 19:00 Lớp Java" }));
    return screen.getByRole("dialog", { name: "Sự kiện" });
  }

  it("shows its details and edits the whole series from its first date", async () => {
    const { calls } = fakeEvents([series]);
    show();
    const box = await openIt();
    expect(box).toHaveTextContent(/17\/12\/2026.*19:00.*Lớp Java.*P2.*Hằng tuần · Nhắc: trước 30 phút/);
    await userEvent.click(within(box).getByRole("button", { name: "Sửa Lớp Java" }));
    const form = screen.getByRole("form", { name: "Sửa sự kiện" });
    expect(within(form).getByLabelText("Ngày bắt đầu")).toHaveValue("2026-09-03");
    const title = within(form).getByLabelText("Tên sự kiện");
    await userEvent.clear(title);
    await userEvent.type(title, "Lớp Go");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(calls).toEqual([["PUT", "/api/v1/calendar/events/1", { title: "Lớp Go", date: "2026-09-03", time: "19:00", note: "P2", lead: "30", repeat: "weekly" }]]);
  });

  it("is deleted only after confirming; Escape drops the question and keeps the dialog", async () => {
    const { calls } = fakeEvents([series]);
    show();
    const box = await openIt();
    await userEvent.click(within(box).getByRole("button", { name: "Xóa Lớp Java" }));
    expect(within(box).getByText("Xóa cả chuỗi lặp này? Không khôi phục được.")).toBeInTheDocument();
    await userEvent.click(within(box).getByRole("button", { name: "Hủy xóa" }));
    await userEvent.click(within(box).getByRole("button", { name: "Xóa Lớp Java" }));
    await userEvent.keyboard("{Escape}");
    expect(screen.getByRole("dialog", { name: "Sự kiện" })).toBeInTheDocument();
    expect(calls).toEqual([]);
    await userEvent.click(screen.getByRole("button", { name: "Xóa Lớp Java" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Lớp Java" }));
    await waitFor(() => expect(screen.queryByRole("button", { name: "Sự kiện 19:00 Lớp Java" })).toBeNull());
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it.each(["delete", "edit"])("reloads and says so when the event to %s is already gone", async (what) => {
    fakeEvents([series], { gone: true });
    show();
    await openIt();
    if (what === "delete") {
      await userEvent.click(screen.getByRole("button", { name: "Xóa Lớp Java" }));
      await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Lớp Java" }));
    } else {
      await userEvent.click(screen.getByRole("button", { name: "Sửa Lớp Java" }));
      await userEvent.click(screen.getByRole("button", { name: "Lưu thay đổi" }));
    }
    expect(await screen.findByRole("status")).toHaveTextContent("Sự kiện này không còn nữa");
    expect(screen.queryByRole("button", { name: "Sự kiện 19:00 Lớp Java" })).toBeNull();
    expect(screen.queryByRole("dialog")).toBeNull();
  });
});

describe("on a phone", () => {
  it("counts each day and lists the pressed one below, with the same actions", async () => {
    phone();
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    const { openTask } = show(fakeTasks([task("a", "Nộp", "2026-12-14")]).source);
    const pick = await screen.findByRole("button", { name: "Thứ Hai, 14/12/2026, 2 việc" });
    expect(pick).toHaveTextContent("142");
    expect(screen.getByRole("heading", { name: /10\/12\/2026/ })).toBeInTheDocument();
    await userEvent.click(pick);
    expect(pick).toHaveAttribute("aria-pressed", "true");
    expect(screen.queryByRole("dialog")).toBeNull();
    const list = screen.getByRole("list", { name: /Việc ngày .*14\/12/ });
    await userEvent.click(within(list).getByRole("button", { name: "Task Nộp" }));
    expect(openTask).toHaveBeenCalledWith("a");
    await userEvent.click(within(list).getByRole("button", { name: "Sự kiện 09:00 Họp" }));
    expect(screen.getByRole("dialog", { name: "Sự kiện" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đóng" }));
    await userEvent.click(screen.getByRole("button", { name: "Thêm task" }));
    expect(screen.getByRole("dialog", { name: "Thêm task" })).toHaveTextContent("14/12/2026");
  });
});

describe("when something cannot be loaded", () => {
  it("still shows tasks without events, and tries again", async () => {
    const server = fakeEvents([event("1", "Họp", "2026-12-14", "09:00")], { fail: true });
    show(fakeTasks([task("a", "Nộp", "2026-12-10")]).source);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được sự kiện");
    expect(screen.getByRole("button", { name: "Task Nộp" })).toBeInTheDocument();
    expect(sum()).not.toHaveTextContent("sự kiện");
    server.state.fail = false;
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByRole("button", { name: "Sự kiện 09:00 Họp" })).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("still shows events without tasks, claims no task counts, and tries again", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    const server = fakeTasks([task("a", "Nộp", "2026-12-10")], { fail: true });
    show(server.source);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được task");
    expect(await screen.findByRole("button", { name: "Sự kiện 09:00 Họp" })).toBeInTheDocument();
    expect(sum()).not.toHaveTextContent("task");
    server.state.fail = false;
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByRole("button", { name: "Task Nộp" })).toBeInTheDocument();
  });

  it("does not call a day empty while its events are on the way or failed", async () => {
    const server = fakeEvents();
    show();
    await grid();
    server.state.fail = true;
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    await screen.findByRole("alert");
    await userEvent.click(dayButton("2027-01-20"));
    expect(screen.getByRole("dialog")).toHaveTextContent("Chưa tải được đủ việc.");
    expect(screen.getByRole("dialog")).not.toHaveTextContent("Chưa có việc nào.");
  });

  it("shows the month looked at after a save that ends once another month is open", async () => {
    let finish: () => void = () => {};
    vi.stubGlobal(
      "fetch",
      vi.fn((url: string, init?: RequestInit) => {
        if (init?.method === "POST") return new Promise<Response>((r) => (finish = () => r(respond(event("n", "Mới", "2026-12-10", "08:00"), 201))));
        return Promise.resolve(respond(url.includes("from=2026-12-28") ? [event("1", "Tháng một", "2027-01-05", "08:00")] : []));
      }),
    );
    show();
    await grid();
    await userEvent.click(screen.getByRole("button", { name: "Thêm sự kiện" }));
    await userEvent.type(screen.getByLabelText("Tên sự kiện"), "Mới");
    await userEvent.click(screen.getByRole("button", { name: "Lưu sự kiện" }));
    await userEvent.click(screen.getByLabelText("Tên sự kiện"));
    await userEvent.keyboard("{Escape}");
    await userEvent.click(await screen.findByRole("button", { name: "Bỏ nội dung" }));
    await userEvent.click(await screen.findByRole("button", { name: "Tháng sau" }));
    await screen.findByRole("button", { name: "Sự kiện 08:00 Tháng một" });
    finish();
    await screen.findByRole("status");
    expect(screen.getByRole("button", { name: "Sự kiện 08:00 Tháng một" })).toBeInTheDocument();
  });

  it("is not overwritten by the late answer for a month already left", async () => {
    let release: (r: Response) => void = () => {};
    vi.stubGlobal(
      "fetch",
      vi.fn((url: string) => {
        if (url.includes("from=2026-12-28")) return new Promise<Response>((r) => (release = r));
        return Promise.resolve(respond(url.includes("from=2027-02-01") ? [event("2", "Tháng hai", "2027-02-05", "08:00")] : []));
      }),
    );
    show();
    await grid();
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    expect(await screen.findByRole("button", { name: "Sự kiện 08:00 Tháng hai" })).toBeInTheDocument();
    release(respond([event("1", "Tháng một", "2027-01-05", "08:00")]));
    await new Promise((r) => setTimeout(r, 20));
    expect(screen.getByRole("button", { name: "Sự kiện 08:00 Tháng hai" })).toBeInTheDocument();
  });
});
