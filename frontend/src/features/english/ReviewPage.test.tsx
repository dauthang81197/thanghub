import { cleanup, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { ReviewPage } from "./ReviewPage";

const ref = (id: string, topic: string, extra: object = {}) => ({
  id, topic, status: "ready", sessionAt: null, scheduled: true, passed: false, bestScore: null, ...extra,
});

function serve(lessons: object[]) {
  vi.stubGlobal("fetch", vi.fn(async () =>
    new Response(JSON.stringify([{ id: "n", text: "x", status: "done", createdAt: "2026-01-01T00:00:00Z", lessons }]), {
      headers: { "Content-Type": "application/json" },
    })));
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it("lists the lessons still to pass by session day, apart from the passed ones", async () => {
  serve([
    ref("1", "Later", { sessionAt: "2030-02-01T15:00:00Z" }),
    ref("2", "Sooner", { sessionAt: "2030-01-01T15:00:00Z", bestScore: 5 }),
    ref("3", "Done", { passed: true, bestScore: 9 }),
    ref("4", "Not written", { status: "pending" }),
  ]);
  render(<ReviewPage />);

  const open = await screen.findByRole("list", { name: "Cần ôn" });
  expect(within(open).getAllByRole("button").map((b) => b.getAttribute("aria-label"))).toEqual([
    "Làm bài: Sooner",
    "Làm bài: Later",
  ]);
  expect(open.textContent).toContain("cao nhất 5/10");
  expect(screen.getByRole("list", { name: "Đã đạt" }).textContent).toContain("Đã đạt 9/10");
  expect(screen.queryByText("Not written")).toBeNull();
});

it("leads to the page for writing mistakes when there is no lesson yet", async () => {
  serve([]);
  const onOpenEnglish = vi.fn();
  render(<ReviewPage onOpenEnglish={onOpenEnglish} />);

  await userEvent.click(await screen.findByRole("button", { name: "Ghi lỗi" }));

  expect(onOpenEnglish).toHaveBeenCalled();
});
