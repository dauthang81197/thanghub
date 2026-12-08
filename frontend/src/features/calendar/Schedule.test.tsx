import { act, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { EventCalendarProps, SchedulerEvent } from "../../shared/ui/EventCalendar";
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

/** The scheduler itself cannot be dragged in jsdom: it is replaced by one that hands over what it was given. */
let grid: EventCalendarProps;
vi.mock("@mui/x-scheduler/event-calendar", () => ({
  EventCalendar: (props: EventCalendarProps) => {
    grid = props;
    return null;
  },
}));

const drawn = (title: string) => grid.events!.find((e) => e.title.endsWith(title))!;
/** What a drop reports: every model as it was, except the dragged one. */
const drop = (title: string, start: string, extra: Partial<SchedulerEvent> = {}) =>
  act(async () => {
    const dragged = drawn(title);
    grid.onEventsChange!(grid.events!.map((e) => (e === dragged ? { ...e, start, ...extra } : e)), {} as never);
  });

async function show(source: TaskSource, mode = "week") {
  window.localStorage.setItem("thanghub.calendar.mode", mode);
  render(<CalendarPage tasks={source} onOpenTask={() => {}} />);
  await waitFor(() => expect(grid?.events?.length).toBeGreaterThan(0));
}

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date("2026-12-09T20:00:00Z"));
});
afterEach(() => {
  grid = undefined as never;
  vi.useRealTimers();
  vi.unstubAllGlobals();
  window.history.replaceState({}, "", "/");
  window.localStorage.clear();
});

describe("what the grid is given", () => {
  it("is an hour-long block, a whole day without a time, and nothing to drag on a series or a finished task", async () => {
    fakeEvents([event("1", "Họp", "2026-12-10", "09:00"), event("2", "Khuya", "2026-12-11", "23:30", { repeat: "daily" })]);
    await show(fakeTasks([task("a", "Nộp", "2026-12-10"), task("b", "Xong", "2026-12-10", { done: true })]).source);
    await waitFor(() => expect(grid.events).toHaveLength(4));
    expect(drawn("Họp")).toMatchObject({ start: "2026-12-10T09:00:00", end: "2026-12-10T10:00:00", draggable: true, timezone: "Asia/Ho_Chi_Minh" });
    expect(drawn("Khuya")).toMatchObject({ end: "2026-12-11T23:59:00", draggable: false });
    expect(drawn("Nộp")).toMatchObject({ allDay: true, start: "2026-12-10", end: "2026-12-11", draggable: true });
    expect(drawn("Xong")).toMatchObject({ draggable: false });
  });
});

describe("dragging", () => {
  it("saves a one-off event at its new Vietnam day and time", async () => {
    const { calls } = fakeEvents([event("1", "Họp", "2026-12-10", "09:00", { lead: 30, note: "P2" })]);
    await show(fakeTasks().source);
    await drop("Họp", "2026-12-11T07:30:00.000Z");
    expect(calls).toEqual([["PUT", "/api/v1/calendar/events/1", { title: "Họp", date: "2026-12-11", time: "14:30", note: "P2", lead: "30", repeat: "none" }]]);
    await waitFor(() => expect(drawn("Họp").start).toBe("2026-12-11T14:30:00"));
  });

  it("keeps the time of an event dropped on a day of the month", async () => {
    const { calls } = fakeEvents([event("1", "Họp", "2026-12-10", "09:00")]);
    await show(fakeTasks().source, "month");
    await drop("Họp", "2026-12-15T00:00:00");
    expect(calls[0][2]).toMatchObject({ date: "2026-12-15", time: "09:00" });
  });

  it("moves a task, dropping its time on the all-day row", async () => {
    fakeEvents();
    const { source, moved } = fakeTasks([task("a", "Nộp", "2026-12-10", { time: "17:00" })]);
    await show(source);
    await drop("Nộp", "2026-12-12", { allDay: true });
    expect(moved).toEqual([expect.objectContaining({ id: "a", date: "2026-12-12", time: null })]);
    await waitFor(() => expect(drawn("Nộp")).toMatchObject({ start: "2026-12-12", allDay: true }));
  });

  it("puts a task back and says so when it cannot be saved", async () => {
    fakeEvents();
    await show(fakeTasks([task("a", "Nộp", "2026-12-10")], { refuse: true }).source);
    await drop("Nộp", "2026-12-12", { allDay: true });
    expect(await screen.findByRole("alert")).toHaveTextContent("Không dời được");
    expect(drawn("Nộp").start).toBe("2026-12-10");
  });
});
