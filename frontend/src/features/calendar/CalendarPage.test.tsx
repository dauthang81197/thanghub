import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { CalendarPage } from "./CalendarPage";

type E = {
  id: string;
  title: string;
  date: string;
  time: string;
  startsAt: string;
  note: string | null;
  lead: number;
  repeat: string;
  startDate: string;
};

const respond = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function fakeCalendar(seed: E[] = [], opts: { failList?: boolean; failOnce?: boolean; reject?: { field: string; detail: string }; hide?: boolean } = {}) {
  const events = [...seed];
  const posted: Record<string, string>[] = [];
  let lists = 0;
  vi.stubGlobal(
    "fetch",
    vi.fn(async (_url: string, init?: RequestInit) => {
      if ((init?.method ?? "GET") === "GET") return opts.failList || (opts.failOnce && lists++ === 0) ? respond({}, 500) : respond(events);
      const body = JSON.parse(String(init?.body));
      posted.push(body);
      if (opts.reject) return respond(opts.reject, 400);
      const created = event(`n${posted.length}`, body.title, body.date, body.time, Number(body.lead), body.note || null);
      if (!opts.hide) events.push(created);
      return respond(created, 201);
    }),
  );
  return { posted };
}

const event = (id: string, title: string, date: string, time: string, lead = 0, note: string | null = null): E => ({
  id,
  title,
  date,
  time,
  startsAt: `${date}T${time}:00+07:00`,
  note,
  lead,
  repeat: "none",
  startDate: date,
});

/** Serves a list that edits and deletes change; with {@code gone} another tab has already removed the event. */
function fakeServer(seed: E[], opts: { gone?: boolean } = {}) {
  let events = [...seed];
  const calls: unknown[][] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? "GET";
      if (method === "GET") return respond(events);
      const body = init?.body ? JSON.parse(String(init.body)) : null;
      calls.push([method, url, body]);
      if (opts.gone) {
        events = [];
        return respond({ detail: "Sự kiện này không còn nữa" }, 404);
      }
      if (method === "DELETE") {
        events = [];
        return new Response(null, { status: 204 });
      }
      events = events.map((e) => ({ ...e, title: body.title }));
      return respond(events[0]);
    }),
  );
  return calls;
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

async function fillAndSave(title: string, date: string, time: string) {
  await userEvent.click((await screen.findAllByRole("button", { name: /Thêm sự kiện/ }))[0]);
  const form = screen.getByRole("form", { name: "Thêm sự kiện" });
  await userEvent.type(within(form).getByLabelText("Tên sự kiện"), title);
  const d = within(form).getByLabelText("Ngày");
  await userEvent.clear(d);
  await userEvent.type(d, date);
  await userEvent.type(within(form).getByLabelText("Giờ"), time);
  await userEvent.click(within(form).getByRole("button", { name: "Lưu sự kiện" }));
}

describe("CalendarPage", () => {
  it("says there is nothing in the next 30 days", async () => {
    fakeCalendar();
    render(<CalendarPage />);
    expect(await screen.findByText("Chưa có sự kiện nào trong 30 ngày tới.")).toBeInTheDocument();
  });

  it("groups events by day in the order the server gives", async () => {
    fakeCalendar([
      event("1", "Sáng", "2026-12-10", "08:00"),
      event("2", "Chiều", "2026-12-10", "15:00", 30, "Phòng 2"),
      event("3", "Hôm sau", "2026-12-11", "09:00"),
    ]);
    render(<CalendarPage />);
    const first = await screen.findByRole("list", { name: /10\/12\/2026/ });
    expect(within(first).getAllByRole("listitem")).toHaveLength(2);
    expect(within(first).getByText("Phòng 2")).toBeInTheDocument();
    expect(within(first).getByText("Nhắc: trước 30 phút")).toBeInTheDocument();
    expect(within(screen.getByRole("list", { name: /11\/12\/2026/ })).getByText("Hôm sau")).toBeInTheDocument();
  });

  it("adds an event with the chosen reminder and shows it", async () => {
    const { posted } = fakeCalendar();
    render(<CalendarPage />);
    await fillAndSave("Học Java", "2199-12-12", "19:30");
    expect(await screen.findByText("Học Java")).toBeInTheDocument();
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
    expect(posted[0]).toEqual({ title: "Học Java", date: "2199-12-12", time: "19:30", note: "", lead: "10", repeat: "none" });
  });

  it("names the wrong field and keeps the dialog open", async () => {
    fakeCalendar([], { reject: { field: "time", detail: "Giờ phải có dạng HH:mm" } });
    render(<CalendarPage />);
    await fillAndSave("x", "2026-12-12", "10:00");
    expect(await screen.findByRole("alert")).toHaveTextContent("Giờ phải có dạng HH:mm");
    expect(screen.getByRole("form", { name: "Thêm sự kiện" })).toBeInTheDocument();
  });

  it("says an event saved outside the window is not listed", async () => {
    fakeCalendar([], { hide: true });
    render(<CalendarPage />);
    await fillAndSave("Thi cuối kỳ", "2199-03-01", "08:00");
    expect(await screen.findByRole("status")).toHaveTextContent(/Đã lưu "Thi cuối kỳ".*ngoài 30 ngày tới/);
    expect(screen.getByRole("status")).not.toHaveTextContent("không có nhắc");
  });

  it("loads again from the retry button", async () => {
    fakeCalendar([event("1", "Học", "2199-12-10", "08:00")], { failOnce: true });
    render(<CalendarPage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được lịch");
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByText("Học")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("says a past event is over and will not be reminded of", async () => {
    fakeCalendar([], { hide: true });
    render(<CalendarPage />);
    await fillAndSave("Đã học", "2000-03-01", "08:00");
    expect(await screen.findByRole("status")).toHaveTextContent(/đã qua nên không hiện.*sẽ không có nhắc/);
  });

  it("moves to the wrong field and ties the message to it", async () => {
    fakeCalendar([], { reject: { field: "time", detail: "Giờ phải có dạng HH:mm" } });
    render(<CalendarPage />);
    await fillAndSave("x", "2199-12-12", "10:00");
    await screen.findByRole("alert");
    expect(screen.getByLabelText("Giờ")).toHaveFocus();
    expect(screen.getByLabelText("Giờ")).toHaveAccessibleDescription("Giờ phải có dạng HH:mm");
  });

  it("defaults the date to today in Vietnam", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date("2026-12-09T20:00:00Z"));
    fakeCalendar();
    render(<CalendarPage />);
    await userEvent.click((await screen.findAllByRole("button", { name: /Thêm sự kiện/ }))[0]);
    expect(screen.getByLabelText("Ngày")).toHaveValue("2026-12-10");
  });

  it("sends the chosen repeat and labels a series in the list", async () => {
    const { posted } = fakeCalendar([{ ...event("1", "Chạy bộ", "2199-12-10", "06:00"), repeat: "daily" }]);
    render(<CalendarPage />);
    expect(await screen.findByText(/Hằng ngày · Nhắc/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Thêm sự kiện" }));
    const form = screen.getByRole("form", { name: "Thêm sự kiện" });
    await userEvent.type(within(form).getByLabelText("Tên sự kiện"), "Lớp Java");
    await userEvent.selectOptions(within(form).getByLabelText("Lặp"), "Hằng tuần");
    await userEvent.type(within(form).getByLabelText("Giờ"), "19:00");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sự kiện" }));
    expect(posted[0].repeat).toBe("weekly");
  });

  it("edits a whole series, starting from its first date", async () => {
    const series = { ...event("1", "Lớp Java", "2199-12-17", "19:00", 30, "P2"), repeat: "weekly", startDate: "2199-12-03" };
    const calls = fakeServer([series]);
    render(<CalendarPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa Lớp Java" }));
    const form = screen.getByRole("form", { name: "Sửa sự kiện" });
    expect(within(form).getByLabelText("Ngày bắt đầu")).toHaveValue("2199-12-03");
    expect(within(form).getByText("Thay đổi áp dụng cho cả chuỗi lặp.")).toBeInTheDocument();
    const title = within(form).getByLabelText("Tên sự kiện");
    await userEvent.clear(title);
    await userEvent.type(title, "Lớp Go");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    expect(await screen.findByText("Lớp Go")).toBeInTheDocument();
    expect(calls).toEqual([
      ["PUT", "/api/v1/calendar/events/1", { title: "Lớp Go", date: "2199-12-03", time: "19:00", note: "P2", lead: "30", repeat: "weekly" }],
    ]);
  });

  it("deletes only after confirming, and Escape or cancel changes nothing", async () => {
    const calls = fakeServer([event("1", "Học", "2199-12-10", "08:00")]);
    render(<CalendarPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa Học" }));
    await userEvent.click(screen.getByRole("button", { name: "Hủy xóa" }));
    await userEvent.click(screen.getByRole("button", { name: "Xóa Học" }));
    await userEvent.keyboard("{Escape}");
    expect(calls).toEqual([]);
    await userEvent.click(screen.getByRole("button", { name: "Xóa Học" }));
    expect(screen.getByText("Xóa sự kiện này? Không khôi phục được.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Học" }));
    expect(await screen.findByText("Chưa có sự kiện nào trong 30 ngày tới.")).toBeInTheDocument();
    expect(calls).toEqual([["DELETE", "/api/v1/calendar/events/1", null]]);
  });

  it.each(["delete", "edit"])("reloads and says so when the event to %s is already gone", async (what) => {
    fakeServer([event("1", "Học", "2199-12-10", "08:00")], { gone: true });
    render(<CalendarPage />);
    if (what === "delete") {
      await userEvent.click(await screen.findByRole("button", { name: "Xóa Học" }));
      await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Học" }));
    } else {
      await userEvent.click(await screen.findByRole("button", { name: "Sửa Học" }));
      await userEvent.click(screen.getByRole("button", { name: "Lưu thay đổi" }));
    }
    expect(await screen.findByRole("status")).toHaveTextContent("Sự kiện này không còn nữa");
    expect(screen.queryByText("Học")).not.toBeInTheDocument();
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("does not claim there will be no reminder after only renaming", async () => {
    fakeServer([event("1", "Đã học", "2000-03-01", "08:00")]);
    render(<CalendarPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa Đã học" }));
    const form = screen.getByRole("form", { name: "Sửa sự kiện" });
    await userEvent.type(within(form).getByLabelText("Tên sự kiện"), " rồi");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    expect(await screen.findByText("Đã học rồi")).toBeInTheDocument();
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("clears an old delete failure on cancel", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(async (_url: string, init?: RequestInit) => {
        if (init?.method !== "DELETE") return respond([event("1", "Học", "2199-12-10", "08:00")]);
        return respond({ detail: "Máy chủ lỗi" }, 500);
      }),
    );
    render(<CalendarPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa Học" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Học" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Máy chủ lỗi");
    await userEvent.click(screen.getByRole("button", { name: "Hủy xóa" }));
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("locks the confirm button while deleting", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((_url: string, init?: RequestInit) =>
        init?.method === "DELETE" ? new Promise<Response>(() => {}) : Promise.resolve(respond([event("1", "Học", "2199-12-10", "08:00")])),
      ),
    );
    render(<CalendarPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa Học" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Học" }));
    expect(screen.getByRole("button", { name: "Xác nhận xóa Học" })).toBeDisabled();
  });
});
