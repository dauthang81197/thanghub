import { describe, expect, it } from "vitest";
import type { Option, Task } from "./api";
import { isForToday } from "./filtering";

const options = [{ id: "done", property: "status", name: "Done", color: "green", position: 1, done: true }] as Option[];
const task = (status: string, due?: string, start?: string) =>
  ({ status, due: due ? { date: due, time: null } : null, start: start ? { date: start, time: null } : null }) as Task;
const today = (t: Task) => isForToday(t, options, "2026-12-29 10:00");

describe("isForToday", () => {
  it("takes what is due today or late, and what has started", () => {
    expect(today(task("todo", "2026-12-29"))).toBe(true);
    expect(today(task("todo", "2026-12-28"))).toBe(true);
    expect(today(task("todo", "2027-01-05", "2026-12-20"))).toBe(true);
    expect(today(task("todo", undefined, "2026-12-29"))).toBe(true);
  });

  it("leaves out later work, undated work and what was finished before", () => {
    expect(today(task("todo", "2026-12-30"))).toBe(false);
    expect(today(task("todo"))).toBe(false);
    expect(today(task("done", "2026-12-28", "2026-12-20"))).toBe(false);
  });

  it("keeps what was due today and is done", () => {
    expect(today(task("done", "2026-12-29"))).toBe(true);
  });
});
