import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import CalendarPage from "./CalendarPage";

type E = { id: string; title: string; date: string; time: string; startsAt: string; note: string | null; lead: number };

const respond = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function fakeCalendar(seed: E[] = [], opts: { failList?: boolean; reject?: { field: string; detail: string }; hide?: boolean } = {}) {
  const events = [...seed];
  const posted: Record<string, string>[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (_url: string, init?: RequestInit) => {
      if ((init?.method ?? "GET") === "GET") return opts.failList ? respond({}, 500) : respond(events);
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
});

afterEach(() => vi.unstubAllGlobals());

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
    await fillAndSave("Học Java", "2026-12-12", "19:30");
    expect(await screen.findByText("Học Java")).toBeInTheDocument();
    expect(posted[0]).toEqual({ title: "Học Java", date: "2026-12-12", time: "19:30", note: "", lead: "10" });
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
    await fillAndSave("Thi cuối kỳ", "2027-03-01", "08:00");
    expect(await screen.findByRole("status")).toHaveTextContent("Đã lưu \"Thi cuối kỳ\"");
  });

  it("offers a retry when the calendar cannot load", async () => {
    fakeCalendar([], { failList: true });
    render(<CalendarPage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được lịch");
  });
});
