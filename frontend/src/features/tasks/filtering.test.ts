import { describe, expect, it } from "vitest";
import type { Column, Option, Task } from "./api";
import { activeCount, defaultOrder, EMPTY, EMPTY_CUSTOM, isOverdue, matches, nowInVietnam, sortBy } from "./filtering";

const opt = (id: string, property: string, name: string, position: number, done = false): Option => ({ id, property, name, color: "gray", position, done });
const OPTIONS = [opt("todo", "status", "Not started", 1), opt("doing", "status", "In progress", 2), opt("done", "status", "Done", 3, true), opt("high", "priority", "High", 1)];
const task = (id: string, extra: Partial<Task> = {}): Task => ({
  id, title: id, description: null, status: "todo", priority: null, effort: null, type: null, tags: [], start: null, due: null, values: {},
  createdAt: `2026-12-0${id.length}T00:00:00Z`, ...extra,
});
const NOW = "2026-12-10 09:00";
const day = (date: string, time: string | null = null) => ({ date, time });

describe("nowInVietnam", () => {
  it("reads the moment in Vietnam, seven hours ahead of UTC", () => {
    expect(nowInVietnam(new Date("2026-12-10T20:30:00Z"))).toBe("2026-12-11 03:30");
  });
});

describe("isOverdue", () => {
  it("counts a day without a time until its end, and never a done task", () => {
    expect(isOverdue(task("a", { due: day("2026-12-09") }), OPTIONS, NOW)).toBe(true);
    expect(isOverdue(task("a", { due: day("2026-12-10") }), OPTIONS, NOW)).toBe(false);
    expect(isOverdue(task("a", { due: day("2026-12-10", "08:00") }), OPTIONS, NOW)).toBe(true);
    expect(isOverdue(task("a", { due: day("2026-12-01"), status: "done" }), OPTIONS, NOW)).toBe(false);
    expect(isOverdue(task("a"), OPTIONS, NOW)).toBe(false);
  });
});

describe("defaultOrder", () => {
  it("puts overdue first, then what is not done by nearest due, then done", () => {
    const list = [
      task("done", { status: "done", due: day("2026-12-01") }),
      task("later", { due: day("2026-12-20") }),
      task("nodue"),
      task("late", { due: day("2026-12-05") }),
      task("soon", { due: day("2026-12-11") }),
    ];
    expect(defaultOrder(list, OPTIONS, NOW).map((t) => t.id)).toEqual(["late", "soon", "later", "nodue", "done"]);
  });
});

describe("matches", () => {
  const list = [
    task("a", { title: "Viết Báo cáo", priority: "high", due: day("2026-12-12"), description: "gửi sếp" }),
    task("b", { status: "done" }),
  ];
  const ids = (c = EMPTY) => list.filter((t) => matches(t, c, [], OPTIONS, NOW)).map((t) => t.id);

  it("keeps everything when nothing is set", () => expect(ids()).toEqual(["a", "b"]));
  it("matches text without case or accents of Vietnamese letters changed", () => {
    expect(ids({ ...EMPTY, title: "báo CÁO" })).toEqual(["a"]);
    expect(ids({ ...EMPTY, description: "sếp" })).toEqual(["a"]);
  });
  it("matches values, and the cells left empty by none", () => {
    expect(ids({ ...EMPTY, status: ["done"] })).toEqual(["b"]);
    expect(ids({ ...EMPTY, priority: ["high"] })).toEqual(["a"]);
    expect(ids({ ...EMPTY, priority: ["none"] })).toEqual(["b"]);
  });
  it("matches a range of days, which leaves out tasks without the day", () => {
    expect(ids({ ...EMPTY, dueFrom: "2026-12-12" })).toEqual(["a"]);
    expect(ids({ ...EMPTY, dueTo: "2026-12-11" })).toEqual([]);
  });
  it("narrows to what is not done and to what is overdue", () => {
    expect(ids({ ...EMPTY, open: true })).toEqual(["a"]);
    expect(ids({ ...EMPTY, overdue: true })).toEqual([]);
  });
  it("filters added columns by their kind", () => {
    const cols: Column[] = [
      { id: "n", name: "Điểm", kind: "number", position: 1 },
      { id: "c", name: "Check", kind: "checkbox", position: 2 },
      { id: "m", name: "Nhóm", kind: "multi", position: 3 },
    ];
    const t = task("x", { values: { n: "7.5", c: true, m: ["g1"] } });
    const hit = (key: string, patch: object) => matches(t, { ...EMPTY, custom: { [key]: { ...EMPTY_CUSTOM, ...patch } } }, cols, OPTIONS, NOW);
    expect(hit("n", { from: "7,5", to: "10" })).toBe(true);
    expect(hit("n", { from: "8" })).toBe(false);
    expect(hit("c", { checked: "no" })).toBe(false);
    expect(hit("m", { choices: ["g1", "g2"] })).toBe(true);
    expect(hit("m", { choices: ["none"] })).toBe(false);
  });
  it("counts the criteria that narrow", () => {
    expect(activeCount(EMPTY, [])).toBe(0);
    expect(activeCount({ ...EMPTY, title: "x", open: true, dueFrom: "2026-12-01" }, ["t1"])).toBe(4);
  });
});

describe("sortBy", () => {
  const list = [task("b", { due: day("2026-12-09") }), task("a"), task("c", { due: day("2026-12-02") })];
  it("sorts both ways and keeps empty cells last", () => {
    expect(sortBy(list, { key: "due", dir: "asc" }, OPTIONS, []).map((t) => t.id)).toEqual(["c", "b", "a"]);
    expect(sortBy(list, { key: "due", dir: "desc" }, OPTIONS, []).map((t) => t.id)).toEqual(["b", "c", "a"]);
  });
  it("sorts statuses by their place in the list and numbers as numbers", () => {
    const s = [task("x", { status: "done" }), task("y", { status: "todo" })];
    expect(sortBy(s, { key: "status", dir: "asc" }, OPTIONS, []).map((t) => t.id)).toEqual(["y", "x"]);
    const cols: Column[] = [{ id: "n", name: "N", kind: "number", position: 1 }];
    const n = [task("p", { values: { n: "10" } }), task("q", { values: { n: "9" } })];
    expect(sortBy(n, { key: "n", dir: "asc" }, OPTIONS, cols).map((t) => t.id)).toEqual(["q", "p"]);
  });
});
