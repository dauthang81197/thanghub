import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ReminderBell } from "./ReminderBell";
import { POLL_MS } from "./useReminders";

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
      if (opts.actStatus) {
        if (opts.actStatus === 404) state.items = [];
        return respond({}, opts.actStatus);
      }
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

  it("treats a reminder already gone as handled", async () => {
    fakeReminders([reminder("1", "Học Java")], { actStatus: 404 });
    render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    await userEvent.click(await screen.findByRole("button", { name: "Đã xem Học Java" }));
    expect(await screen.findByText("Không có nhắc nào.")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("does not claim there is nothing when the list cannot load", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => respond({}, 500)));
    render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    expect(await screen.findByText("Không tải được nhắc, đang thử lại.")).toBeInTheDocument();
    expect(screen.queryByText("Không có nhắc nào.")).not.toBeInTheDocument();
  });

  it("asks again as soon as the tab is looked at", async () => {
    vi.useFakeTimers();
    const state = fakeReminders();
    const { container } = render(<ReminderBell />);
    await act(() => vi.advanceTimersByTimeAsync(0));
    state.items = [reminder("1", "Mới")];
    document.dispatchEvent(new Event("visibilitychange"));
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(container.querySelector(".dot")).not.toBeNull();
  });

  it("ignores an older answer that arrives after a newer one", async () => {
    let releaseOld: (r: Response) => void = () => {};
    let gets = 0;
    vi.stubGlobal(
      "fetch",
      vi.fn((_url: string, init?: RequestInit) => {
        if (init?.method === "POST") return Promise.resolve(new Response(null, { status: 204 }));
        gets++;
        if (gets === 1) return Promise.resolve(respond([reminder("1", "Học Java")]));
        if (gets === 2) return new Promise<Response>((resolve) => (releaseOld = resolve));
        return Promise.resolve(respond([]));
      }),
    );
    render(<ReminderBell />);
    await userEvent.click(screen.getByRole("button", { name: /Nhắc việc/ }));
    await screen.findByText("Học Java");
    document.dispatchEvent(new Event("visibilitychange")); // this poll hangs
    await userEvent.click(screen.getByRole("button", { name: "Đã xem Học Java" }));
    await screen.findByText("Không có nhắc nào.");
    await act(async () => releaseOld(respond([reminder("1", "Học Java")])));
    expect(screen.queryByText("Học Java")).not.toBeInTheDocument();
  });

  it("closes on Escape and on a press outside", async () => {
    fakeReminders();
    render(<ReminderBell />);
    const button = screen.getByRole("button", { name: /Nhắc việc/ });
    await userEvent.click(button);
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("region", { name: "Danh sách nhắc" })).not.toBeInTheDocument();
    await userEvent.click(button);
    await userEvent.click(document.body);
    expect(screen.queryByRole("region", { name: "Danh sách nhắc" })).not.toBeInTheDocument();
  });
});

describe("ReminderBell after a change elsewhere", () => {
  it("asks again at once", async () => {
    const state = fakeReminders([reminder("r1", "Uống thuốc")]);
    const bell = render(<ReminderBell dataVersion={0} />);
    expect(await screen.findByText("1")).toBeInTheDocument();
    state.items = [];
    bell.rerender(<ReminderBell dataVersion={1} />);
    await waitFor(() => expect(screen.queryByText("1")).not.toBeInTheDocument());
  });
});
