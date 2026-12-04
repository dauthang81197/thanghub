import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ExpensePage } from "./ExpensePage";

/** Every figure here is made up. */
const row = (month: string | null, over: Record<string, unknown> = {}) => ({
  month,
  income: "10000000.00",
  expense: "300000.00",
  saved: "3000000.00",
  withdrawn: "0.00",
  netSaving: "3000000.00",
  savingRate: "30.0",
  days: 30,
  dailyExpense: "10000.00",
  ...over,
});
const emptyReport = {
  from: "2026-12",
  to: "2026-12",
  months: [row("2026-12", { income: "0.00", expense: "0.00", netSaving: "0.00", savingRate: null, days: 0, dailyExpense: "0.00" })],
  total: row(null, { days: 0 }),
  categories: [],
  days: [],
};
const fullReport = {
  from: "2026-09",
  to: "2026-10",
  months: [row("2026-09"), row("2026-10", { netSaving: "-1000000.00", savingRate: null, income: "0.00", days: 10, dailyExpense: "20000.00" })],
  total: row(null, { days: 40, netSaving: "2000000.00", savingRate: "20.0" }),
  categories: [{ categoryId: "c1", name: "Ăn uống", byMonth: ["100000.00", "200000.00"], total: "300000.00", share: "100.0", monthlyAverage: "150000.00" }],
  days: [
    { date: "2026-09-03", expense: "100000.00" },
    { date: "2026-10-10", expense: "200000.00" },
  ],
};
const outcome = {
  added: 2,
  duplicates: 1,
  newCategories: ["Ăn uống"],
  problems: [{ row: 7, reason: "Thiếu danh mục" }],
  months: [{ month: "2026-09", rows: 3, added: 2, income: "10000000.00", expense: "100000.00", saved: "3000000.00", withdrawn: "500000.00", netSaving: "2500000.00" }],
};

function backend(opts: { refuse?: string } = {}) {
  let imported = false;
  const posted: unknown[] = [];
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const summary = () => ({
    month: "2026-12",
    totalIncome: "10000000.00",
    totalExpense: "0.00",
    balance: "10000000.00",
    totalSaved: "2000000.00",
    totalWithdrawn: "500000.00",
    netSaving: "1500000.00",
    savingRate: "15.0",
    expenseByCategory: [],
    incomeByCategory: [],
  });
  const entries = [
    { id: "e1", kind: "saving", amount: "2000000.00", currency: "VND", date: "2026-12-02", categoryId: "c2", categoryName: "Tiết kiệm", note: null },
    { id: "e2", kind: "withdraw", amount: "500000.00", currency: "VND", date: "2026-12-01", categoryId: "c2", categoryName: "Tiết kiệm", note: null },
  ];
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(url, "http://localhost").pathname;
    if (path.startsWith("/api/v1/expense/import")) {
      if (opts.refuse) return respond({ detail: opts.refuse, field: "file" }, 400);
      if (path.endsWith("/preview")) return respond(outcome);
      imported = true;
      return respond(outcome);
    }
    if (path === "/api/v1/expense/report") return respond(imported ? fullReport : emptyReport);
    if (path === "/api/v1/expense/summary") return respond(summary());
    if (path === "/api/v1/expense/entries" && init?.method === "POST") {
      posted.push(JSON.parse(String(init.body)));
      return respond(entries[0], 201);
    }
    if (path === "/api/v1/expense/entries") return respond(entries);
    if (path === "/api/v1/categories") return respond([{ id: "c2", name: "Tiết kiệm", archived: false }]);
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", fetchMock);
  const calls = (suffix: string) => fetchMock.mock.calls.filter(([url]) => String(url).endsWith(suffix)).length;
  return { calls, posted };
}

afterEach(() => vi.unstubAllGlobals());

const press = (name: string) => userEvent.click(screen.getByRole("button", { name }));
const workbook = () => new File(["x"], "so.xlsx");
async function choose(file: File) {
  await press("Nhập Excel");
  await userEvent.upload(screen.getByTestId("file xlsx"), file, { applyAccept: false });
}

describe("importing a workbook", () => {
  it("shows what would happen and writes nothing when closed", async () => {
    const server = backend();
    render(<ExpensePage />);
    await choose(workbook());
    const preview = await screen.findByRole("region", { name: "Xem trước" });
    expect(preview).toHaveTextContent("2 khoản mới, 1 khoản đã có, 1 dòng lỗi");
    expect(preview).toHaveTextContent("Sẽ tạo danh mục: Ăn uống.");
    expect(preview).toHaveTextContent("Dòng 7: Thiếu danh mục");
    expect(preview).toHaveTextContent("Tiết kiệm +2.500.000 ₫");
    await press("Đóng");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(server.calls("/import")).toBe(0);
  });

  it("imports after confirmation and the report and overview load again", async () => {
    const server = backend();
    render(<ExpensePage />);
    await press("Tổng hợp");
    expect(await screen.findByText("Chưa có khoản nào. Thêm khoản hoặc nhập từ Excel.")).toBeInTheDocument();
    const summaries = server.calls("/expense/summary");
    await choose(workbook());
    await userEvent.click(await screen.findByRole("button", { name: "Nhập 2 khoản" }));
    expect(await screen.findByText("Đã nhập 2 khoản.")).toBeInTheDocument();
    expect(await screen.findByRole("table", { name: "Theo tháng" })).toBeInTheDocument();
    expect(server.calls("/import")).toBe(1);
    await waitFor(() => expect(server.calls("/expense/summary")).toBeGreaterThan(summaries));
  });

  it("refuses another kind of file before sending it", async () => {
    const server = backend();
    render(<ExpensePage />);
    await choose(new File(["x"], "so.csv"));
    expect(await screen.findByText("Chỉ nhận file Excel .xlsx.")).toBeInTheDocument();
    expect(server.calls("/preview")).toBe(0);
  });

  it("says what the server found wrong with the file", async () => {
    backend({ refuse: 'File không có sheet "Giao dịch"' });
    render(<ExpensePage />);
    await choose(workbook());
    expect(await screen.findByText('File không có sheet "Giao dịch"')).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Nhập \d/ })).not.toBeInTheDocument();
  });
});

describe("several months", () => {
  it("puts months, categories and days side by side", async () => {
    backend();
    render(<ExpensePage />);
    await choose(workbook());
    await userEvent.click(await screen.findByRole("button", { name: "Nhập 2 khoản" }));
    await press("Tổng hợp");

    const months = await screen.findByRole("table", { name: "Theo tháng" });
    const september = within(months).getByRole("row", { name: /^9\/2026/ });
    expect(september).toHaveTextContent("30%");
    const october = within(months).getByRole("row", { name: /^10\/2026/ });
    expect(october).toHaveTextContent("-1.000.000 ₫");
    expect(october).toHaveTextContent("–");
    expect(screen.getByRole("list", { name: "Thu, chi, tiết kiệm theo tháng" })).toHaveTextContent("Rút ròng");
    expect(within(screen.getByRole("table", { name: "Chi theo danh mục" })).getByRole("row", { name: /^Ăn uống/ })).toHaveTextContent("150.000 ₫");

    // The newest month first; every counted day has a row.
    expect(within(screen.getByRole("list", { name: "Chi theo ngày, tháng 10/2026" })).getAllByRole("listitem")).toHaveLength(10);
    await userEvent.selectOptions(screen.getByLabelText("Tháng"), "2026-09");
    const days = within(screen.getByRole("list", { name: "Chi theo ngày, tháng 9/2026" })).getAllByRole("listitem");
    expect(days).toHaveLength(30);
    expect(days[2]).toHaveTextContent("03/09100.000 ₫");
  });
});

describe("savings", () => {
  it("shows them apart from income and spending", async () => {
    backend();
    render(<ExpensePage />);
    const totals = await screen.findByLabelText("Tổng của tháng");
    expect(totals).toHaveTextContent("Tiết kiệm (gửi − rút)+1.500.000 ₫15% thu nhập");
    expect(screen.getByText("Gửi", { selector: ".badge" })).toBeInTheDocument();
    expect(screen.getByText("Rút", { selector: ".badge" })).toBeInTheDocument();
  });

  it("records a deposit into savings by hand", async () => {
    const server = backend();
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");
    await press("Thêm khoản");
    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await userEvent.click(within(form).getByRole("button", { name: "Gửi tiết kiệm" }));
    await userEvent.type(within(form).getByLabelText("Số tiền"), "100000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "c2");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));
    expect(await screen.findByText("Đã ghi khoản gửi tiết kiệm 100.000 ₫.")).toBeInTheDocument();
    expect(server.posted).toEqual([expect.objectContaining({ kind: "saving", amount: "100000" })]);
  });
});
