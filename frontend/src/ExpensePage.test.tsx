import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import ExpensePage from "./ExpensePage";

type Entry = Record<string, string | null>;

const cents = (amount: string | null) => Math.round(Number(amount) * 100);
const fixed = (c: number) => (c / 100).toFixed(2);

function summaryOf(month: string, entries: Entry[]) {
  const totals = (kind: string) => {
    const byCategory = new Map<string, { categoryId: string; name: string; c: number }>();
    for (const e of entries.filter((x) => x.kind === kind)) {
      const key = String(e.categoryId);
      const row = byCategory.get(key) ?? { categoryId: key, name: String(e.categoryName), c: 0 };
      row.c += cents(e.amount);
      byCategory.set(key, row);
    }
    return [...byCategory.values()].sort((a, b) => b.c - a.c);
  };
  const expense = totals("expense");
  const income = totals("income");
  const sum = (rows: { c: number }[]) => rows.reduce((n, r) => n + r.c, 0);
  const view = (rows: { categoryId: string; name: string; c: number }[]) =>
    rows.map((r) => ({ categoryId: r.categoryId, name: r.name, total: fixed(r.c) }));
  return {
    month,
    totalIncome: fixed(sum(income)),
    totalExpense: fixed(sum(expense)),
    balance: fixed(sum(income) - sum(expense)),
    expenseByCategory: view(expense),
    incomeByCategory: view(income),
  };
}

/** A tiny in-memory backend behind fetch. */
function fakeBackend(opts: { rejectEntryWith?: { field: string; detail: string }; seed?: Entry[] } = {}) {
  const categories: { id: string; name: string }[] = [];
  const entries: Entry[] = [...(opts.seed ?? [])];
  const respond = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    const parsed = new URL(url, "http://localhost");
    const path = parsed.pathname;
    const month = parsed.searchParams.get("month") ?? "2026-12";
    const inMonth = () => entries.filter((e) => String(e.date).startsWith(month));
    if (path === "/api/v1/categories" && init?.method === "POST") {
      if (categories.some((c) => c.name.toLowerCase() === body.name.toLowerCase())) {
        return respond({ detail: "Đã có danh mục này", field: "name" }, 409);
      }
      const category = { id: `c${categories.length + 1}`, name: body.name as string };
      categories.push(category);
      return respond(category, 201);
    }
    if (path === "/api/v1/categories") return respond(categories);
    if (path === "/api/v1/expense/entries" && init?.method === "POST") {
      if (opts.rejectEntryWith) {
        return respond({ detail: opts.rejectEntryWith.detail, field: opts.rejectEntryWith.field }, 400);
      }
      const entry = {
        id: `e${entries.length + 1}`,
        kind: body.kind,
        amount: `${body.amount}.00`,
        currency: "VND",
        date: body.date ?? "2026-12-02",
        categoryId: body.categoryId,
        categoryName: categories.find((c) => c.id === body.categoryId)?.name ?? "",
        note: body.note || null,
      };
      entries.push(entry);
      return respond(entry, 201);
    }
    if (path === "/api/v1/expense/entries") return respond(inMonth());
    if (path === "/api/v1/expense/summary") return respond(summaryOf(month, inMonth()));
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

afterEach(() => vi.unstubAllGlobals());

describe("ExpensePage", () => {
  it("creates a category, records an expense and lists it", async () => {
    fakeBackend();
    render(<ExpensePage />);
    expect(await screen.findByText("Chưa có khoản nào trong tháng này.")).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText("Tên danh mục"), "Ăn uống");
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
    expect(await screen.findByRole("option", { name: "Ăn uống" })).toBeInTheDocument();

    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "50000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Ăn uống");
    await userEvent.type(within(form).getByLabelText("Ghi chú"), "phở");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    const list = await screen.findByRole("list", { name: "Các khoản trong tháng" });
    expect(within(list).getByText("Chi")).toBeInTheDocument();
    expect(within(list).getByText(/50\.000/)).toBeInTheDocument();
    expect(within(list).getByText("Ăn uống")).toBeInTheDocument();
    expect(within(list).getByText("phở")).toBeInTheDocument();
  });

  it("shows income with its own label", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await userEvent.type(await screen.findByLabelText("Tên danh mục"), "Lương");
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
    await screen.findByRole("option", { name: "Lương" });

    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await userEvent.selectOptions(within(form).getByLabelText("Loại"), "income");
    await userEvent.type(within(form).getByLabelText("Số tiền"), "1000000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Lương");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    const list = await screen.findByRole("list", { name: "Các khoản trong tháng" });
    expect(within(list).getByText("Thu")).toBeInTheDocument();
  });

  it("names the wrong field when the server rejects an entry", async () => {
    fakeBackend({ rejectEntryWith: { field: "amount", detail: "Số tiền phải lớn hơn 0" } });
    render(<ExpensePage />);
    const form = await screen.findByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "0");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Số tiền: Số tiền phải lớn hơn 0");
    expect(screen.queryByRole("list", { name: "Các khoản trong tháng" })).not.toBeInTheDocument();
  });

  it("explains a duplicate category name", async () => {
    fakeBackend();
    render(<ExpensePage />);
    const input = await screen.findByLabelText("Tên danh mục");
    await userEvent.type(input, "Ăn uống");
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
    await screen.findByRole("option", { name: "Ăn uống" });

    await userEvent.type(screen.getByLabelText("Tên danh mục"), "ăn uống");
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Tên danh mục: Đã có danh mục này");
  });

  const seed = (kind: string, amount: string, date: string, category: string): Entry => ({
    id: `${kind}-${amount}-${date}`,
    kind,
    amount,
    currency: "VND",
    date,
    categoryId: category,
    categoryName: category,
    note: null,
  });

  it("shows totals, balance and per-category sums, split by thu and chi", async () => {
    fakeBackend({
      seed: [
        seed("income", "6000000.00", "2026-12-03", "Lương"),
        seed("income", "4000000.00", "2026-12-10", "Lương"),
        seed("expense", "30000.00", "2026-12-02", "Ăn uống"),
        seed("expense", "70000.00", "2026-12-03", "Ăn uống"),
        seed("expense", "50000.00", "2026-12-04", "Đi lại"),
      ],
    });
    render(<ExpensePage />);

    const totals = await screen.findByLabelText("Tổng của tháng");
    expect(totals).toHaveTextContent("Tổng thu10.000.000 ₫");
    expect(totals).toHaveTextContent("Tổng chi150.000 ₫");
    expect(totals).toHaveTextContent("Chênh lệch+9.850.000 ₫");

    const spent = screen.getByRole("list", { name: "Chi theo danh mục" });
    const rows = within(spent).getAllByRole("listitem");
    expect(rows[0]).toHaveTextContent("Ăn uống 100.000 ₫");
    expect(rows[1]).toHaveTextContent("Đi lại 50.000 ₫");
    expect(within(screen.getByRole("list", { name: "Thu theo danh mục" })).getByText(/Lương/)).toHaveTextContent(
      "Lương 10.000.000 ₫",
    );
    expect(screen.getByRole("heading", { name: "Tháng 12/2026" })).toBeInTheDocument();
  });

  it("shows a negative balance when spending beats income", async () => {
    fakeBackend({ seed: [seed("expense", "5000.00", "2026-12-02", "Ăn uống")] });
    render(<ExpensePage />);
    expect(await screen.findByLabelText("Tổng của tháng")).toHaveTextContent("Chênh lệch-5.000 ₫");
  });

  it("moves between months and the numbers follow", async () => {
    fakeBackend({
      seed: [
        seed("expense", "100000.00", "2026-12-02", "Ăn uống"),
        seed("expense", "40000.00", "2026-11-30", "Đi lại"),
      ],
    });
    render(<ExpensePage />);
    expect(await screen.findByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi100.000 ₫");

    await userEvent.click(screen.getByRole("button", { name: "Tháng trước" }));
    expect(await screen.findByRole("heading", { name: "Tháng 11/2026" })).toBeInTheDocument();
    expect(screen.getByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi40.000 ₫");
    expect(within(screen.getByRole("list", { name: "Các khoản trong tháng" })).getByText("2026-11-30")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    await userEvent.click(screen.getByRole("button", { name: "Tháng sau" }));
    expect(await screen.findByRole("heading", { name: "Tháng 1/2027" })).toBeInTheDocument();
  });

  it("rolls over the year when moving back from January", async () => {
    fakeBackend({ seed: [seed("expense", "1000.00", "2026-01-05", "Ăn uống")] });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");
    for (let i = 0; i < 12; i++) {
      await userEvent.click(screen.getByRole("button", { name: "Tháng trước" }));
    }
    expect(await screen.findByRole("heading", { name: "Tháng 12/2025" })).toBeInTheDocument();
  });

  it("shows zero totals and a note for a month with no entries", async () => {
    fakeBackend();
    render(<ExpensePage />);
    const totals = await screen.findByLabelText("Tổng của tháng");
    expect(totals).toHaveTextContent("Tổng thu0 ₫");
    expect(totals).toHaveTextContent("Chênh lệch0 ₫");
    expect(screen.getByText("Chưa có khoản nào trong tháng này.")).toBeInTheDocument();
  });

  it("tells thu from chi with words, not only colour", async () => {
    fakeBackend({
      seed: [seed("income", "1000.00", "2026-12-02", "Lương"), seed("expense", "500.00", "2026-12-02", "Ăn uống")],
    });
    render(<ExpensePage />);
    const list = await screen.findByRole("list", { name: "Các khoản trong tháng" });
    expect(within(list).getByText("Thu")).toBeInTheDocument();
    expect(within(list).getByText("Chi")).toBeInTheDocument();
  });
});
