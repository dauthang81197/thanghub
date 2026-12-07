import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ExpensePage } from "./ExpensePage";

/** Every figure here is made up. */
const plan = {
  salary: "20000000",
  rent: "4000000",
  savingPercent: "25",
  dailySpend: "200000",
  payday: "5",
  balanceDate: "2026-12-01",
  totalMoney: "30000000",
  savingsBalance: "12000000",
  emergencyRent: "4000000",
  emergencyLiving: "4000000",
  emergencyMonths: "3",
  emergencyTight: "6000000",
  emergencyBonus: "3000000",
  emergencyTetSpend: "6000000",
  forecastFrom: "2026-11-20",
  tetDate: "2027-02-06",
  tetBonus: "10000000",
  tetBudget: "8000000",
  notes: "Chỉ dùng quỹ khi cần",
  excludedCategoryIds: ["c1"],
  dues: [{ name: "Khoản A", amount: "1000000", dueOn: null, paid: false }],
};
const period = (from: string | null, actual: string | null) => ({
  from,
  to: from === null ? null : "2027-01-05",
  days: 31,
  income: "20000000.00",
  rent: "4000000.00",
  saving: "5000000.00",
  expected: "6200000.00",
  left: "4800000.00",
  actual,
  actualLeft: actual,
  difference: actual,
});
const overview = {
  today: {
    from: "2026-12-05",
    to: "2027-01-05",
    days: 31,
    elapsed: 31,
    spentToday: "400000.00",
    usual: "200000.00",
    cap: "354839.00",
    status: "over_cap",
    spent: "12000000.00",
    average: "387097.00",
    projected: "12000000.00",
    max: "11000000.00",
    overPace: true,
    difference: "1000000.00",
    needed: null,
  },
  spendable: {
    asOf: "2026-12-01",
    nextPayday: "2026-12-05",
    totalMoney: "30000000.00",
    savings: "12000000.00",
    owed: "1000000.00",
    amount: "17000000.00",
    days: 4,
    perDay: "4250000.00",
    outdated: true,
  },
  forecast: {
    periods: [period("2026-12-05", null)],
    total: period(null, "0.00"),
    tet: { payday: "2027-02-05", salary: "20000000.00", bonus: "10000000.00", budget: "8000000.00", left: "22000000.00", gathered: "51600000.00" },
  },
  emergency: {
    essential: "8000000.00",
    target: "24000000.00",
    minimum: "18000000.00",
    savings: "12800000.00",
    transfer: "5000000.00",
    gap: "11200000.00",
    months: "1.6",
    percent: "53.3",
    reachedWithBonus: "2027-03-05",
    reachedWithout: null,
    milestones: [],
  },
};

function backend(start: "none" | "saved", alerts: unknown[] = [], shown: unknown = overview) {
  let reads = 0;
  let saved = start === "saved";
  let left = alerts;
  const sent: unknown[] = [];
  const dismissed: unknown[] = [];
  const respond = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/expense/plan/read") return respond({ values: { ...plan, excludedCategoryIds: undefined, dues: undefined, rent: undefined }, missing: ["Kế hoạch tiết kiệm: Tiền nhà"] });
    if (path === "/api/v1/expense/plan") {
      if (init?.method === "PUT") {
        const body = JSON.parse(String(init.body));
        sent.push(body);
        if (body.rent === "") return respond({ detail: "Cần nhập số", field: "rent" }, 400);
        saved = true;
        return respond({ plan: body, overview });
      }
      reads++;
      return respond(saved ? { plan, overview: shown } : { plan: null, overview: null });
    }
    if (path === "/api/v1/expense/alerts/dismiss") {
      dismissed.push(JSON.parse(String(init?.body)));
      left = [];
      return new Response(null, { status: 204 });
    }
    if (path === "/api/v1/expense/budgets") return respond({ month: "2026-12", total: null, categories: [], alerts: left });
    if (path === "/api/v1/expense/summary")
      return respond({ month: "2026-12", totalIncome: "0.00", totalExpense: "0.00", balance: "0.00", totalSaved: "0.00", totalWithdrawn: "0.00", netSaving: "0.00", savingRate: null, expenseByCategory: [], incomeByCategory: [] });
    if (path === "/api/v1/expense/entries") return init?.method === "POST" ? respond({}, 201) : respond([]);
    if (path === "/api/v1/categories") return respond([{ id: "c1", name: "Tiền nhà", archived: false }, { id: "c2", name: "Ăn uống", archived: false }]);
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", fetchMock);
  return { sent, dismissed, reads: () => reads };
}

const workbook = () => new File(["x"], "so.xlsx");

afterEach(() => vi.unstubAllGlobals());

describe("savings plan tab", () => {
  it("fills the form from a workbook, saves nothing until asked, and shows a refused field", async () => {
    const api = backend("none");
    const user = userEvent.setup();
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    await screen.findByText(/Chưa có kế hoạch/);
    await user.upload(screen.getByTestId("file kế hoạch"), workbook());
    const form = await screen.findByRole("form", { name: "Giả định kế hoạch" });
    expect(within(form).getByLabelText("Lương mỗi kỳ")).toHaveValue("20000000");
    expect(within(form).getByLabelText("Tiền nhà mỗi tháng")).toHaveValue("4000000");
    expect(within(form).getByText("Kế hoạch tiết kiệm: Tiền nhà")).toBeInTheDocument();
    expect(within(form).getByRole("checkbox", { name: "Tiền nhà" })).toBeChecked();
    expect(api.sent).toHaveLength(0);

    await user.click(within(form).getByRole("button", { name: "Lưu" }));
    expect(await within(form).findByText("Chưa lưu: Cần nhập số")).toBeInTheDocument();

    await user.type(within(within(form).getByRole("group", { name: "Mỗi kỳ lương" })).getByLabelText("Tiền nhà"), "4000000");
    await user.click(within(form).getByRole("button", { name: "Thêm khoản phải trả" }));
    const due = within(form).getByRole("group", { name: "Khoản phải trả 1" });
    await user.type(within(due).getByLabelText("Tên khoản"), "Khoản B");
    await user.type(within(due).getByLabelText("Số tiền"), "500000");
    await user.click(within(form).getByRole("button", { name: "Lưu" }));
    await screen.findByRole("region", { name: "Dự báo đến Tết" });
    expect(api.sent[1]).toMatchObject({ rent: "4000000", excludedCategoryIds: ["c1"], dues: [{ name: "Khoản B", amount: "500000", dueOn: null, paid: false }] });
    expect(screen.queryByRole("form")).not.toBeInTheDocument();
  });

  it("shows today, what is left, the forecast and the fund; closing the form changes nothing", async () => {
    const api = backend("saved");
    const user = userEvent.setup();
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    const today = await screen.findByRole("region", { name: "Hôm nay và kỳ lương này" });
    expect(today).toHaveTextContent("Vượt trần tối đa");
    expect(today).toHaveTextContent("05/12/2026 đến 04/01/2027");
    expect(today).toHaveTextContent("Đã hết kỳ");
    expect(today).toHaveTextContent("sẽ vượt 1.000.000 ₫");
    expect(screen.getByRole("region", { name: "Còn tiêu đến ngày lương" })).toHaveTextContent("Ngày lương đó đã qua");
    const row = within(screen.getByRole("table", { name: "Dự báo đến Tết" })).getByRole("row", { name: /05\/12 – 04\/01/ });
    expect(within(row).getAllByText("–")).toHaveLength(3);
    const fund = screen.getByRole("region", { name: "Quỹ dự phòng" });
    expect(fund).toHaveTextContent("1,6 tháng");
    expect(fund).toHaveTextContent("Chưa đạt trong 12 kỳ lương tới");
    expect(screen.getByRole("region", { name: "Quy tắc" })).toHaveTextContent("Chỉ dùng quỹ khi cần");

    await user.click(screen.getByRole("button", { name: "Sửa giả định" }));
    const form = screen.getByRole("form", { name: "Giả định kế hoạch" });
    await user.type(within(form).getByLabelText("Lương mỗi kỳ"), "0");
    await user.click(within(form).getByRole("button", { name: "Hủy" }));
    await waitFor(() => expect(screen.queryByRole("form")).not.toBeInTheDocument());
    expect(api.sent).toHaveLength(0);
  });

  it("asks before Esc drops a change made only with a checkbox", async () => {
    backend("saved");
    const user = userEvent.setup();
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    await user.click(await screen.findByRole("button", { name: "Sửa giả định" }));
    await user.click(screen.getByRole("checkbox", { name: "Đã trả" }));
    await user.keyboard("{Escape}");
    expect(screen.getByText("Bỏ nội dung đang nhập?")).toBeInTheDocument();
  });

  it("gives no date for a fund with nothing to reach", async () => {
    backend("saved", [], { ...overview, emergency: { ...overview.emergency, target: "0.00", reachedWithBonus: null } });
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    expect(await screen.findByRole("region", { name: "Quỹ dự phòng" })).not.toHaveTextContent("Chưa đạt");
  });

  it("asks to fix the Tết date when no pay period is left before it", async () => {
    backend("saved", [], { ...overview, forecast: { ...overview.forecast, periods: [] } });
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    expect(await screen.findByRole("region", { name: "Dự báo đến Tết" })).toHaveTextContent('Sửa "Ngày mùng 1 Tết"');
    expect(screen.getByRole("region", { name: "Quỹ dự phòng" })).toBeInTheDocument();
  });

  it("works the plan out again after an entry is added", async () => {
    const api = backend("saved");
    const user = userEvent.setup();
    render(<ExpensePage tab="plan" onTab={() => {}} />);
    await screen.findByRole("region", { name: "Quỹ dự phòng" });
    expect(api.reads()).toBe(1);
    await user.click(screen.getByRole("button", { name: /Thêm khoản/ }));
    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await user.type(within(form).getByLabelText("Số tiền"), "50000");
    await user.click(within(form).getByRole("button", { name: "Ghi khoản" }));
    await waitFor(() => expect(api.reads()).toBe(2));
  });

  it("says on the overview how to spend and how far the fund has got", async () => {
    backend("saved");
    const onTab = vi.fn();
    render(<ExpensePage onTab={onTab} />);
    const advice = await screen.findByRole("region", { name: "Nên tiêu thế nào" });
    await waitFor(() => expect(advice).toHaveTextContent("Cần giữ mỗi ngày còn lại"));
    expect(screen.getByRole("list", { name: "Tiến độ tiết kiệm" })).toHaveTextContent("Quỹ dự phòng");
    await userEvent.click(within(advice).getByRole("button", { name: "Chi tiết" }));
    expect(onTab).toHaveBeenCalledWith("plan");
  });

  it("puts the plan's warnings on the dashboard, where they can be hidden", async () => {
    const api = backend("saved", [
      { scope: "plan:2026-12-10", level: "daymax", categoryId: null, name: "", amount: "354839.00", spent: "400000.00", percent: 112 },
      { scope: "plan:2026-12-05", level: "pace", categoryId: null, name: "", amount: "11000000.00", spent: "12000000.00", percent: 109 },
    ]);
    const counts: number[] = [];
    const user = userEvent.setup();
    render(<ExpensePage tab="overview" onTab={() => {}} onAlerts={(n) => counts.push(n)} />);
    const alerts = await screen.findByRole("status", { name: "Cảnh báo ngân sách" });
    expect(alerts).toHaveTextContent("Vượt trần ngày: hôm nay đã chi 400.000 ₫, trần 354.839 ₫");
    expect(alerts).toHaveTextContent("Chi nhanh hơn kế hoạch: cả kỳ lương dự phóng 12.000.000 ₫, tối đa 11.000.000 ₫");
    expect(counts.at(-1)).toBe(2);
    await user.click(within(alerts).getByRole("button", { name: "Ẩn cảnh báo vượt trần ngày" }));
    await waitFor(() => expect(counts.at(-1)).toBe(0));
    expect(api.dismissed).toEqual([{ month: "2026-12", scope: "plan:2026-12-10", level: "daymax" }]);
  });
});
