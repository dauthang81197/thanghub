import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import ReminderBell, { POLL_MS } from "./ReminderBell";

type R = { id: string; title: string; eventAt: string; dueAt: string };

const respond = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const reminder = (id: string, title: string): R => ({ id, title, eventAt: "2026-12-10T03:00:00Z", dueAt: "2026-12-10T02:50:00Z" });

function fakeReminders(seed: R[] = [], opts: { actStatus?: number } = {}) {
  const state = { items: [...seed], calls: [] as string[] };
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      if ((init?.method ?? "GET") === "GET") return respond(state.items);
      state.calls.push(url);
      if (opts.actStatus) return respond({}, opts.actStatus);
      state.items = state.items.filter((r) => !url.includes(`/${r.id}/`));
      return new Response(null, { status: 204 });
    }),
  );
  return state;
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("ReminderBell", () => {
  it("shows no dot without reminders", async () => {
    fakeReminders();
    const { container } = render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    expect(screen.getByText("Không có nhắc nào.")).toBeInTheDocument();
    expect(container.querySelector(".dot")).toBeNull();
  });

  it("shows a dot, then the reminder with the event time in Vietnam", async () => {
    fakeReminders([reminder("1", "Học Java")]);
    const { container } = render(<ReminderBell />);
    await waitFor(() => expect(container.querySelector(".dot")).not.toBeNull());
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    expect(screen.getByText("Học Java")).toBeInTheDocument();
    expect(screen.getByText(/Sự kiện lúc 10:00/)).toBeInTheDocument();
  });

  it.each([
    ["Đã xem", "seen"],
    ["Hoãn 10 phút", "snooze"],
  ])("%s calls the server and drops the reminder and the dot", async (label, path) => {
    const state = fakeReminders([reminder("1", "Học Java")]);
    const { container } = render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    await userEvent.click(await screen.findByRole("button", { name: `${label} Học Java` }));
    await waitFor(() => expect(screen.getByText("Không có nhắc nào.")).toBeInTheDocument());
    expect(state.calls).toEqual([`/api/v1/reminders/1/${path}`]);
    expect(container.querySelector(".dot")).toBeNull();
  });

  it("says so when the action fails", async () => {
    fakeReminders([reminder("1", "Học Java")], { actStatus: 500 });
    render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    await userEvent.click(await screen.findByRole("button", { name: "Đã xem Học Java" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không lưu được");
  });

  it("picks up a reminder that comes due while the page is open", async () => {
    vi.useFakeTimers();
    const state = fakeReminders();
    const { container } = render(<ReminderBell />);
    await act(() => vi.advanceTimersByTimeAsync(0));
    state.items = [reminder("1", "Mới")];
    await act(() => vi.advanceTimersByTimeAsync(POLL_MS));
    expect(container.querySelector(".dot")).not.toBeNull();
    expect(POLL_MS).toBeLessThanOrEqual(30_000);
  });
});
