import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from "vitest";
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
  const moved: CalendarTask[] = [];
  const source: TaskSource = {
    move: async (to) => {
      if (opts.refuse) throw new Error("down");
      moved.push(to);
      tasks.splice(tasks.findIndex((t) => t.id === to.id), 1, to);
    },
    list: async () => {
      if (state.fail) throw new Error("down");
      return [...tasks];
    },
    create: async (title, date, time) => {
      if (opts.refuse) throw new Error("down");
      created.push(time ? [title, date, time] : [title, date]);
      tasks.push(task(`n${created.length}`, title, date, { time: time ?? null }));
    },
  };
  return { source, created, moved, state };
}

function show(source: TaskSource = fakeTasks().source) {
  const openTask = vi.fn();
  const view = render(<CalendarPage tasks={source} onOpenTask={openTask} />);
  return { openTask, ...view };
}

const sum = () => screen.getByRole("group", { name: "Hôm nay" });
/** An event or task drawn on the calendar, by the words in its name. */
// Drawing the grid takes longer than the default wait on a busy machine.
const slow = { timeout: 5000 };
const drawn = (name: RegExp) => screen.findByRole("button", { name }, slow);
const next = (unit = "tháng") => userEvent.click(screen.getAllByRole("button", { name: `${unit} sau` })[0]);
const askedFor = (asked: string[], from: string, to: string) => waitFor(() => expect(asked).toContain(`/api/v1/calendar/events?from=${from}&to=${to}`));
/** The calendar is up once what it stands on has loaded. Its toolbar has one "today" per screen size. */
const ready = () => screen.findAllByRole("button", { name: "Hôm nay" }, slow);
const toToday = async () => userEvent.click((await ready())[0]);
const press = (name: string | RegExp) => userEvent.click(screen.getByRole("button", { name }));

// The page fetches its grid on demand; fetched here so no test spends its own time on it.
beforeAll(() => import("./components/Schedule"), 30_000);

// "Today" is Thursday 10 December 2026 in Vietnam, while it is still the 9th in UTC.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date("2026-12-09T20:00:00Z"));
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  window.history.replaceState({}, "", "/");
  window.localStorage.clear();
});

describe("the calendar", () => {
  it("opens on the month holding today and asks for the weeks it shows", async () => {
    const { asked } = fakeEvents();
    show();
    await ready();
    await askedFor(asked, "2026-11-30", "2027-01-03");
    await next();
    await askedFor(asked, "2026-12-28", "2027-01-31");
    asked.length = 0;
    await toToday();
    await askedFor(asked, "2026-11-30", "2027-01-03");
  });

  it("draws events and dated tasks, marking tasks and leaving undated ones out", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    show(fakeTasks([task("a", "Nộp", "2026-12-15", { time: "17:00" }), task("b", "Mua vé", "2026-12-17", { done: true }), task("c", "Không ngày", null)]).source);
    expect(await drawn(/^Họp, 09:00/)).toBeInTheDocument();
    expect(await drawn(/^☐ Nộp, 17:00/)).toBeInTheDocument();
    expect(await drawn(/^☑ Mua vé/)).toBeInTheDocument();
    expect(screen.queryByText(/Không ngày/)).toBeNull();
  });

  it("sends a pressed task to the Task module", async () => {
    fakeEvents();
    const { openTask } = show(fakeTasks([task("a", "Nộp", "2026-12-15")]).source);
    await userEvent.click(await drawn(/^☐ Nộp/));
    expect(openTask).toHaveBeenCalledWith("a");
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("remembers the way of looking and the day", async () => {
    const { asked } = fakeEvents();
    window.localStorage.setItem("thanghub.calendar.mode", "week");
    const first = show();
    await ready();
    await askedFor(asked, "2026-12-07", "2026-12-13");
    await next("tuần");
    await askedFor(asked, "2026-12-14", "2026-12-20");
    first.unmount();
    asked.length = 0;
    show();
    await askedFor(asked, "2026-12-14", "2026-12-20");
  });

  it("asks for twelve days in the list view, and falls back to the month for an unknown choice", async () => {
    const { asked } = fakeEvents();
    window.localStorage.setItem("thanghub.calendar.mode", "agenda");
    const first = show();
    await askedFor(asked, "2026-12-10", "2026-12-21");
    first.unmount();
    window.history.replaceState({}, "", "/");
    window.localStorage.setItem("thanghub.calendar.mode", "year");
    show();
    await askedFor(asked, "2026-11-30", "2027-01-03");
  });
});

describe("today at a glance", () => {
  const tasks = [
    ...["a", "b", "c"].map((x) => task(x, `Nay ${x}`, "2026-12-10")),
    task("done", "Xong rồi", "2026-12-10", { done: true }),
    ...["1", "2", "3", "4"].map((x) => task(`q${x}`, `Trễ ${x}`, `2026-11-0${x}`)),
    task("s", "Chỉ bắt đầu", "2026-12-01", { due: false }),
  ];

  it("counts today's events, tasks due today and overdue ones, and lists them", async () => {
    fakeEvents([event("1", "A", "2026-12-10", "08:00"), event("2", "B", "2026-12-10", "20:00")]);
    const { openTask } = show(fakeTasks(tasks).source);
    await waitFor(() => expect(sum()).toHaveTextContent(/2 sự kiện.*3 task đến hạn.*4 task quá hạn/));
    await userEvent.click(within(sum()).getByRole("button", { name: "4 task quá hạn" }));
    const list = within(screen.getByRole("dialog", { name: "Task quá hạn" })).getAllByRole("listitem");
    expect(list).toHaveLength(4);
    await userEvent.click(within(list[0]).getByRole("button", { name: "Task Trễ 1, 01/11/2026" }));
    expect(openTask).toHaveBeenCalledWith("q1");
  });
});

describe("adding things", () => {
  it("starts the header button on today and shows what was saved", async () => {
    const { calls } = fakeEvents();
    show();
    await ready();
    await press("Thêm sự kiện");
    const form = screen.getByRole("form", { name: "Thêm sự kiện" });
    expect(within(form).getByLabelText("Ngày")).toHaveValue("2026-12-10");
    await userEvent.type(within(form).getByLabelText("Tên sự kiện"), "Khám răng");
    await userEvent.type(within(form).getByLabelText("Giờ"), "14:00");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sự kiện" }));
    expect(await drawn(/^Khám răng, 14:00/)).toBeInTheDocument();
    expect(calls[0][2]).toMatchObject({ date: "2026-12-10", lead: "10", repeat: "none" });
    expect(screen.queryByRole("dialog")).toBeNull();
  });

  it("names the wrong field and keeps the dialog open", async () => {
    fakeEvents([], { reject: { field: "time", detail: "Giờ phải có dạng HH:mm" } });
    show();
    await ready();
    await press("Thêm sự kiện");
    await userEvent.type(screen.getByLabelText("Tên sự kiện"), "x");
    await press("Lưu sự kiện");
    expect(await screen.findByRole("alert")).toHaveTextContent("Giờ phải có dạng HH:mm");
  });
});

describe("an event on the calendar", () => {
  const series = event("1", "Lớp Java", "2026-12-17", "19:00", { lead: 30, note: "P2", repeat: "weekly", startDate: "2026-09-03" });

  async function openIt() {
    await userEvent.click(await drawn(/^Lớp Java, 19:00/));
    return screen.getByRole("dialog", { name: "Sự kiện" });
  }

  it("shows its details and edits the whole series from its first date", async () => {
    const { calls } = fakeEvents([series]);
    show();
    const box = await openIt();
    expect(box).toHaveTextContent(/17\/12\/2026.*19:00.*Lớp Java.*P2.*Hằng tuần · Nhắc: trước 30 phút/);
    await userEvent.click(within(box).getByRole("button", { name: "Sửa Lớp Java" }));
    const form = screen.getByRole("form", { name: "Sửa sự kiện" });
    const title = within(form).getByLabelText("Tên sự kiện");
    await userEvent.clear(title);
    await userEvent.type(title, "Lớp Go");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(calls).toEqual([["PUT", "/api/v1/calendar/events/1", { title: "Lớp Go", date: "2026-09-03", time: "19:00", note: "P2", lead: "30", repeat: "weekly" }]]);
  });

  it("is deleted only after confirming", async () => {
    const { calls } = fakeEvents([series]);
    show();
    await openIt();
    await press("Xóa Lớp Java");
    expect(calls).toEqual([]);
    await press("Xác nhận xóa Lớp Java");
    await waitFor(() => expect(screen.queryByRole("button", { name: /^Lớp Java/ })).toBeNull());
  });

  it("reloads and says so when it is already gone", async () => {
    fakeEvents([series], { gone: true });
    show();
    await openIt();
    await press("Sửa Lớp Java");
    await press("Lưu thay đổi");
    expect(await screen.findByRole("status")).toHaveTextContent("Sự kiện này không còn nữa");
    expect(screen.queryByRole("button", { name: /^Lớp Java/ })).toBeNull();
  });
});

describe("when something cannot be loaded", () => {
  it("still shows tasks without events, and tries again", async () => {
    const server = fakeEvents([event("1", "Họp", "2026-12-14", "09:00")], { fail: true });
    show(fakeTasks([task("a", "Nộp", "2026-12-10")]).source);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được sự kiện");
    expect(await drawn(/^☐ Nộp/)).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Chưa tải được đủ việc.");
    expect(sum()).not.toHaveTextContent("sự kiện");
    server.state.fail = false;
    await press("Thử lại");
    expect(await drawn(/^Họp, 09:00/)).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("still shows events without tasks and claims no task counts", async () => {
    fakeEvents([event("1", "Họp", "2026-12-14", "09:00")]);
    show(fakeTasks([], { fail: true }).source);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được task");
    expect(await drawn(/^Họp, 09:00/)).toBeInTheDocument();
    expect(sum()).not.toHaveTextContent("task");
  });
});

describe("calendar data changed from outside the page", () => {
  it("is loaded again without leaving the month being viewed", async () => {
    const api = fakeEvents();
    const { source } = fakeTasks();
    const page = render(<CalendarPage tasks={source} onOpenTask={() => {}} dataVersion={0} />);
    await ready();
    await next();
    await askedFor(api.asked, "2026-12-28", "2027-01-31");
    const before = api.asked.length;
    page.rerender(<CalendarPage tasks={source} onOpenTask={() => {}} dataVersion={1} />);
    await waitFor(() => expect(api.asked.slice(before).some((url) => url.includes("to=2027-01-31"))).toBe(true));
  });
});
