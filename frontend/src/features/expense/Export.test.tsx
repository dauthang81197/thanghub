import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ExpensePage } from "./ExpensePage";

/** Every figure here is made up. */
const file = (day: string) => ({ day, createdAt: `${day}T03:00:00Z`, size: 4000, entries: 12 });

function backend(opts: { configured?: boolean; refuse?: boolean } = {}) {
  let files = [file("2026-12-03")];
  let failure: { reason: string; at: string } | null = null;
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetched: string[] = [];
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(url, "http://localhost").pathname;
    const state = () => respond({ configured: opts.configured ?? true, auto: true, upToDate: files.length > 1, failure, files });
    if (path === "/api/v1/expense/backup" && init?.method === "POST") {
      if (opts.refuse) {
        failure = { reason: "Không kết nối được nơi sao lưu, hãy thử lại sau", at: "2026-12-04T03:00:00Z" };
        return respond({ detail: failure.reason }, 503);
      }
      files = [file("2026-12-04"), ...files];
      return state();
    }
    if (path === "/api/v1/expense/backup") return state();
    if (path === "/api/v1/expense/export" || path.startsWith("/api/v1/expense/backup/")) {
      fetched.push(path);
      return new Response("xlsx");
    }
    if (path === "/api/v1/expense/summary")
      return respond({ month: "2026-12", totalIncome: "0.00", totalExpense: "0.00", balance: "0.00", totalSaved: "0.00", totalWithdrawn: "0.00", netSaving: "0.00", savingRate: null, expenseByCategory: [], incomeByCategory: [] });
    if (path === "/api/v1/expense/entries" || path === "/api/v1/categories") return respond([]);
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", fetchMock);
  const saved: string[] = [];
  URL.createObjectURL = vi.fn(() => "blob:x");
  URL.revokeObjectURL = vi.fn();
  vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (this: HTMLAnchorElement) {
    saved.push(this.download);
  });
  return { fetched, saved };
}

async function open(user: ReturnType<typeof userEvent.setup>) {
  render(<ExpensePage tab="overview" onTab={() => {}} />);
  await user.click(screen.getByRole("button", { name: "Xuất Excel" }));
  return screen.findByRole("dialog", { name: "Xuất Excel" });
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("export and backups", () => {
  it("downloads the current file and an older one, and backs up on demand", async () => {
    const api = backend();
    const user = userEvent.setup();
    const dialog = await open(user);
    expect(await within(dialog).findByText(/còn thay đổi chưa sao lưu/)).toBeInTheDocument();
    await user.click(within(dialog).getByRole("button", { name: "Tải file Excel hiện tại" }));
    await waitFor(() => expect(api.saved[0]).toMatch(/^chi-tieu-\d{4}-\d{2}-\d{2}\.xlsx$/));
    await user.click(within(dialog).getByRole("button", { name: "Tải bản ngày 03/12/2026" }));
    await waitFor(() => expect(api.saved).toContain("chi-tieu-2026-12-03.xlsx"));
    expect(api.fetched).toEqual(["/api/v1/expense/export", "/api/v1/expense/backup/2026-12-03"]);
    await user.click(within(dialog).getByRole("button", { name: "Sao lưu ngay" }));
    expect(await within(dialog).findByText("Đã sao lưu.")).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Tải bản ngày 04/12/2026" })).toBeInTheDocument();
    expect(dialog).toHaveTextContent("đã gồm mọi thay đổi");
  });

  it("says why a backup failed", async () => {
    backend({ refuse: true });
    const user = userEvent.setup();
    const dialog = await open(user);
    await user.click(await within(dialog).findByRole("button", { name: "Sao lưu ngay" }));
    expect(await within(dialog).findByRole("alert")).toHaveTextContent("Không kết nối được nơi sao lưu");
    expect(await within(dialog).findByText(/bị lỗi/)).toBeInTheDocument();
  });

  it("still offers the current file without storage", async () => {
    backend({ configured: false });
    const user = userEvent.setup();
    const dialog = await open(user);
    expect(await within(dialog).findByText(/Chưa cấu hình nơi sao lưu/)).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Tải file Excel hiện tại" })).toBeEnabled();
    expect(within(dialog).queryByRole("button", { name: "Sao lưu ngay" })).not.toBeInTheDocument();
  });
});
