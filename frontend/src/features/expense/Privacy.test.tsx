import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { IDLE_MS, PrivacyProvider } from "../../shared/privacy";
import { ExpensePage, type ExpenseTab } from "./ExpensePage";

/** Every figure and the code here are made up. */
const SALARY = /31\.?234\.?567/;
const CODE = "424242";
const summary = {
  month: "2026-12",
  totalIncome: "31234567.00",
  totalExpense: "45000.00",
  balance: "31189567.00",
  totalSaved: "0.00",
  totalWithdrawn: "0.00",
  netSaving: "0.00",
  savingRate: "12.3",
  expenseByCategory: [],
  incomeByCategory: [{ categoryId: "c1", name: "Lương", total: "31234567.00" }],
};
const entry = (id: string, kind: string, amount: string, note: string) => ({ id, kind, amount, currency: "VND", date: "2026-12-01", categoryId: "c1", note });
const budgets = {
  month: "2026-12",
  total: null,
  categories: [],
  alerts: [],
  income: { amount: "31234567.00", earned: "31234567.00", remaining: "0.00", percent: 100 },
};

function backend(opts: { unconfigured?: boolean; held?: Promise<void>; alerts?: unknown[] } = {}) {
  const calls: string[] = [];
  const respond = (body: unknown, status = 200) => new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => {
    calls.push(url);
    if (url === "/api/v1/privacy/unlock") {
      await opts.held;
      if (opts.unconfigured) return respond({ detail: "Máy chủ chưa cấu hình mã PIN (EXPENSE_PIN)" }, 503);
      return JSON.parse(String(init?.body)).pin === CODE ? respond(null, 204) : respond({ field: "pin", detail: "Mã PIN không đúng" }, 400);
    }
    if (url.includes("/summary")) return respond(summary);
    if (url.includes("/budgets")) return respond({ ...budgets, alerts: opts.alerts ?? [] });
    if (url.includes("/balance")) return respond({ balance: { total: "31234567.00", savings: "0.00", free: "31234567.00", since: "2026-12-01", recorded: "0.00", income: "31234567.00", expense: "0.00" } });
    if (url.includes("/report")) {
      const row = (month: string | null) => ({ month, income: "31234567.00", expense: "45000.00", saved: "0.00", withdrawn: "0.00", netSaving: "0.00", savingRate: "12.3", days: 4, dailyExpense: "11250.00" });
      return respond({ from: "2026-12", to: "2026-12", months: [row("2026-12")], total: row(null), categories: [], days: [] });
    }
    if (url.includes("/entries") && init?.method === "POST") return respond(entry("3", "income", "31234567.00", ""), 201);
    if (url.includes("/entries")) return respond([entry("1", "income", "31234567.00", "kỳ này"), entry("2", "expense", "45000.00", "phở")]);
    if (url.includes("/categories")) return respond([{ id: "c1", name: "Lương", archived: false }]);
    return respond({});
  }));
  return calls;
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

const show = (tab: ExpenseTab = "overview", scope = "expense") => (
  <PrivacyProvider scope={scope}>
    <ExpensePage tab={tab} />
  </PrivacyProvider>
);

async function open(code = CODE) {
  await userEvent.click(screen.getByRole("button", { name: "Hiện số liệu lương" }));
  const dialog = await screen.findByRole("dialog", { name: "Nhập mã PIN" });
  await userEvent.type(within(dialog).getByLabelText("Mã PIN"), code);
  await userEvent.click(within(dialog).getByRole("button", { name: "Mở" }));
}

describe("salary figures", () => {
  it("are not on the page until the right code is given, and leave it again on closing the eye", async () => {
    backend();
    const { container } = render(show());
    expect(await screen.findByText("Đang ẩn 1 khoản thu.")).toBeInTheDocument();
    expect(container.textContent).not.toMatch(SALARY);
    expect(container.textContent).not.toContain("kỳ này");
    expect(container.textContent).not.toContain("12,3");
    expect(screen.getByText(/phở/)).toBeInTheDocument();

    await open("000000");
    expect(await screen.findByText("Mã PIN không đúng")).toBeInTheDocument();
    expect(document.body.textContent).not.toMatch(SALARY);
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));

    await open();
    await waitFor(() => expect(container.textContent).toMatch(SALARY));
    expect(screen.getByText(/kỳ này/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Che số liệu lương" }));
    expect(container.textContent).not.toMatch(SALARY);
  });

  it.each([
    ["the window loses the focus", () => window.dispatchEvent(new Event("blur"))],
    ["the app is hidden", () => {
      vi.spyOn(document, "visibilityState", "get").mockReturnValue("hidden");
      document.dispatchEvent(new Event("visibilitychange"));
    }],
  ])("are covered when %s", async (_name, leave) => {
    backend();
    const { container } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    await waitFor(() => expect(container.textContent).toMatch(SALARY));
    act(() => void leave());
    expect(container.textContent).not.toMatch(SALARY);
    vi.restoreAllMocks();
  });

  it("stay while a file is being chosen", async () => {
    backend();
    const { container } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    await waitFor(() => expect(container.textContent).toMatch(SALARY));
    const chooser = document.body.appendChild(Object.assign(document.createElement("input"), { type: "file" }));
    act(() => {
      chooser.click();
      window.dispatchEvent(new Event("blur"));
    });
    expect(container.textContent).toMatch(SALARY);
    act(() => {
      window.dispatchEvent(new Event("focus"));
      window.dispatchEvent(new Event("blur"));
    });
    expect(container.textContent).not.toMatch(SALARY);
    chooser.remove();
  });

  it("are covered after five minutes of nothing and on another screen", async () => {
    backend();
    const { container, rerender } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    vi.useFakeTimers({ shouldAdvanceTime: true });
    await open();
    await waitFor(() => expect(container.textContent).toMatch(SALARY));
    act(() => void vi.advanceTimersByTime(IDLE_MS + 1000));
    expect(container.textContent).not.toMatch(SALARY);

    vi.useRealTimers();
    await open();
    await waitFor(() => expect(container.textContent).toMatch(SALARY));
    rerender(show("overview", "tasks"));
    expect(container.textContent).not.toMatch(SALARY);
  });

  it("include today's balance, which is not even asked for while covered", async () => {
    const calls = backend();
    const { container } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    expect(calls.some((c) => c.includes("/balance"))).toBe(false);
    await open();
    const card = await screen.findByRole("region", { name: "Số dư hiện tại" });
    await waitFor(() => expect(card.textContent ?? "").toMatch(/Mốc ngày/));
    expect(calls.some((c) => c.includes("/balance"))).toBe(true);
    await userEvent.click(screen.getByRole("button", { name: "Che số liệu lương" }));
    expect(container.textContent).not.toMatch(SALARY);
  });

  it("keep the plan unread and the Excel dialogs shut until the code is given", async () => {
    const calls = backend();
    const { rerender } = render(show("plan"));
    expect(await screen.findByText("Kế hoạch có số lương nên đang được che.")).toBeInTheDocument();
    expect(calls.some((c) => c.includes("/plan"))).toBe(false);

    rerender(show("overview"));
    await userEvent.click(screen.getByRole("button", { name: "Xuất Excel" }));
    const dialog = await screen.findByRole("dialog", { name: "Nhập mã PIN" });
    await userEvent.click(within(dialog).getByRole("button", { name: "Hủy" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
  });

  it("are left out of the report, its scale included, and of the plan's ceilings", async () => {
    const alert = { scope: "total", name: "", level: "daymax", spent: "45000.00", amount: "31234567.00", percent: 1 };
    backend({ alerts: [alert] });
    const { container, rerender } = render(show("overview"));
    expect(await screen.findByText(/Vượt trần ngày/)).toBeInTheDocument();
    expect(container.textContent).not.toMatch(SALARY);

    rerender(show("report"));
    expect(await screen.findByRole("table", { name: "Theo tháng" })).toBeInTheDocument();
    expect(container.textContent).not.toMatch(SALARY);
    expect(container.textContent).not.toContain("12,3");
    expect(container.querySelector<HTMLElement>(".bar.income")?.style.width).toBe("0%");
    expect(container.querySelector<HTMLElement>(".bar.expense")?.style.width).toBe("100%");
  });

  it("say so when the server has no code, and do not open for an answer to a closed dialog", async () => {
    backend({ unconfigured: true });
    const first = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    expect(await screen.findByText(/chưa cấu hình mã PIN/)).toBeInTheDocument();
    first.unmount();

    let answer = () => {};
    backend({ held: new Promise<void>((done) => (answer = done)) });
    const { container } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    await act(async () => answer());
    expect(container.textContent).not.toMatch(SALARY);
    expect(screen.getByRole("button", { name: "Hiện số liệu lương" })).toBeInTheDocument();
  });

  it("do not open when the app was left while the code was being checked", async () => {
    let answer = () => {};
    backend({ held: new Promise<void>((done) => (answer = done)) });
    const { container } = render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    act(() => void window.dispatchEvent(new Event("blur")));
    await act(async () => answer());
    expect(container.textContent).not.toMatch(SALARY);
  });

  it("take an open income form and the income goal dialog away for good", async () => {
    backend();
    render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await open();
    await userEvent.click(await screen.findByRole("button", { name: "Sửa mục tiêu thu" }));
    await screen.findByRole("dialog", { name: "Mục tiêu thu nhập" });
    act(() => void window.dispatchEvent(new Event("blur")));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    await open();
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

    await userEvent.click(screen.getByRole("button", { name: "Thêm khoản" }));
    const form = await screen.findByRole("dialog", { name: "Thêm khoản" });
    await userEvent.click(within(form).getByRole("button", { name: "Thu" }));
    act(() => void window.dispatchEvent(new Event("blur")));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
  });

  it("are not named when income is recorded while covered", async () => {
    backend();
    render(show());
    await screen.findByText("Đang ẩn 1 khoản thu.");
    await userEvent.click(screen.getByRole("button", { name: "Thêm khoản" }));
    const form = await screen.findByRole("dialog", { name: "Thêm khoản" });
    await userEvent.click(within(form).getByRole("button", { name: "Thu" }));
    await userEvent.type(within(form).getByLabelText("Số tiền"), "31234567");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));
    expect(await screen.findByText("Đã ghi khoản thu.")).toBeInTheDocument();
    expect(document.body.textContent).not.toMatch(SALARY);
  });
});
