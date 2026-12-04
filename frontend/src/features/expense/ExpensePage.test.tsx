import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ExpensePage } from "./ExpensePage";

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
  const saved = sum(totals("saving"));
  const withdrawn = sum(totals("withdraw"));
  return {
    month,
    totalSaved: fixed(saved),
    totalWithdrawn: fixed(withdrawn),
    netSaving: fixed(saved - withdrawn),
    savingRate: sum(income) ? (((saved - withdrawn) * 100) / sum(income)).toFixed(1) : null,
    totalIncome: fixed(sum(income)),
    totalExpense: fixed(sum(expense)),
    balance: fixed(sum(income) - sum(expense)),
    expenseByCategory: view(expense),
    incomeByCategory: view(income),
  };
}

/** A tiny in-memory backend behind fetch. */
function fakeBackend(opts: { rejectEntryWith?: { field: string; detail: string }; seed?: Entry[]; categoryNames?: string[] } = {}) {
  const categories: { id: string; name: string; archived: boolean }[] = (opts.categoryNames ?? []).map((n) => ({
    id: n,
    name: n,
    archived: false,
  }));
  const entries: Entry[] = (opts.seed ?? []).map((e) => ({ ...e }));
  const budget: { total?: string; cats: Record<string, string>; dismissed: Set<string> } = {
    cats: {},
    dismissed: new Set(),
  };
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
      const category = { id: `c${categories.length + 1}`, name: body.name as string, archived: false };
      categories.push(category);
      return respond(category, 201);
    }
    const catMatch = path.match(/^\/api\/v1\/categories\/([^/]+)(?:\/(archive|unarchive))?$/);
    if (catMatch) {
      const category = categories.find((c) => c.id === decodeURIComponent(catMatch[1]));
      if (!category) return respond({ detail: "Danh mục không tồn tại" }, 404);
      if (catMatch[2]) category.archived = catMatch[2] === "archive";
      else {
        if (categories.some((c) => c !== category && c.name.toLowerCase() === body.name.toLowerCase())) {
          return respond({ detail: "Đã có danh mục này", field: "name" }, 409);
        }
        category.name = body.name;
        for (const e of entries.filter((x) => x.categoryId === category.id)) e.categoryName = body.name;
      }
      return respond(category);
    }
    const entryMatch = path.match(/^\/api\/v1\/expense\/entries\/(.+)$/);
    if (entryMatch) {
      const index = entries.findIndex((e) => e.id === entryMatch[1]);
      if (index < 0) return respond({ detail: "Khoản không còn tồn tại" }, 404);
      if (init?.method === "DELETE") {
        entries.splice(index, 1);
        return new Response(null, { status: 204 });
      }
      entries[index] = {
        ...entries[index],
        kind: body.kind,
        amount: `${Number(body.amount).toFixed(2)}`,
        date: body.date ?? entries[index].date,
        categoryId: body.categoryId,
        categoryName: categories.find((c) => c.id === body.categoryId)?.name ?? "",
        note: body.note || null,
      };
      return respond(entries[index]);
    }
    if (path === "/api/v1/expense/budgets" && !init?.method) {
      const spentBy = (id: string | null) =>
        inMonth()
          .filter((e) => e.kind === "expense" && (id === null || e.categoryId === id))
          .reduce((n, e) => n + cents(e.amount), 0);
      const usage = (id: string | null, name: string, amount: string) => {
        const spent = spentBy(id);
        const limit = cents(amount);
        return {
          categoryId: id,
          name,
          archived: categories.find((c) => c.id === id)?.archived ?? false,
          amount,
          spent: fixed(spent),
          remaining: fixed(limit - spent),
          percent: Math.floor((spent * 100) / limit),
        };
      };
      const total = budget.total ? usage(null, "Cả tháng", budget.total) : null;
      const cats = Object.entries(budget.cats).map(([id, amount]) => usage(id, categories.find((c) => c.id === id)?.name ?? "", amount));
      const alerts = [total ? ["total", total] : null, ...cats.map((u) => [u.categoryId, u])]
        .filter((x): x is [string, ReturnType<typeof usage>] => x !== null && month === "2026-12")
        .flatMap(([scope, u]) => {
          const level = u.percent >= 100 ? "over" : u.percent >= 80 ? "near" : null;
          return level && !budget.dismissed.has(`${scope}:${level}`)
            ? [{ scope, level, categoryId: u.categoryId, name: u.name, amount: u.amount, spent: u.spent, percent: u.percent }]
            : [];
        });
      return respond({ month, total, categories: cats, alerts });
    }
    const budgetMatch = path.match(/^\/api\/v1\/expense\/budgets\/(total|categories\/(.+))$/);
    if (budgetMatch) {
      const id = budgetMatch[2] ? decodeURIComponent(budgetMatch[2]) : null;
      if (init?.method === "DELETE") {
        if (id) delete budget.cats[id];
        else budget.total = undefined;
        return new Response(null, { status: 204 });
      }
      if (!(Number(body.amount) > 0)) return respond({ detail: "Số tiền phải lớn hơn 0", field: "amount" }, 400);
      const amount = Number(body.amount).toFixed(2);
      if (id) budget.cats[id] = amount;
      else budget.total = amount;
      return new Response(null, { status: 204 });
    }
    if (path === "/api/v1/expense/alerts/dismiss") {
      budget.dismissed.add(`${body.scope}:${body.level}`);
      return new Response(null, { status: 204 });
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
  return Object.assign(fetchMock, { entries, categories, budget });
}

afterEach(() => vi.unstubAllGlobals());

const openAdd = () => userEvent.click(screen.getByRole("button", { name: "Thêm khoản" }));
const goTab = (name: "Tổng quan" | "Danh mục") => userEvent.click(screen.getByRole("button", { name }));
async function createCategoryViaTab(name: string) {
  await goTab("Danh mục");
  await userEvent.type(await screen.findByLabelText("Tên danh mục"), name);
  await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
  await screen.findByRole("button", { name: `Đổi tên ${name}` });
  await goTab("Tổng quan");
}

describe("ExpensePage", () => {
  it("creates a category, records an expense and lists it", async () => {
    fakeBackend();
    render(<ExpensePage />);
    expect(await screen.findByText("Chưa có khoản nào trong tháng này.")).toBeInTheDocument();

    await createCategoryViaTab("Ăn uống");
    await openAdd();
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
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Đã ghi khoản chi 50.000 ₫.");
  });

  it("shows income with its own label", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await createCategoryViaTab("Lương");
    await openAdd();

    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await userEvent.click(within(form).getByRole("button", { name: "Thu" }));
    await userEvent.type(within(form).getByLabelText("Số tiền"), "1000000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Lương");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    const list = await screen.findByRole("list", { name: "Các khoản trong tháng" });
    expect(within(list).getByText("Thu")).toBeInTheDocument();
  });

  it("names the wrong field when the server rejects an entry", async () => {
    fakeBackend({ rejectEntryWith: { field: "amount", detail: "Số tiền phải lớn hơn 0" } });
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await openAdd();
    const form = await screen.findByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "0");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Số tiền phải lớn hơn 0");
    expect(within(form).getByLabelText("Số tiền")).toHaveAttribute("aria-invalid", "true");
    expect(within(form).getByLabelText("Số tiền")).toHaveValue("0"); // what was typed is kept
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(screen.queryByRole("list", { name: "Các khoản trong tháng" })).not.toBeInTheDocument();
  });

  it("explains a duplicate category name", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await goTab("Danh mục");
    const input = await screen.findByLabelText("Tên danh mục");
    await userEvent.type(input, "Ăn uống");
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục" }));
    await screen.findByRole("button", { name: "Đổi tên Ăn uống" });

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
    expect(rows[0]).toHaveTextContent("Ăn uống 100.000 ₫ 67%");
    expect(rows[1]).toHaveTextContent("Đi lại 50.000 ₫ 33%");
    expect(within(screen.getByRole("list", { name: "Thu theo danh mục" })).getByText(/Lương/).closest("li")).toHaveTextContent(
      "Lương 10.000.000 ₫ 100%",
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
    expect(within(screen.getByRole("list", { name: "Các khoản trong tháng" })).getByText("30/11/2026")).toBeInTheDocument();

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

  const SEED = [seed("expense", "50000.00", "2026-12-02", "Ăn uống")];
  const NAMES = ["Ăn uống", "Đi lại"];

  it("edits an entry and the totals follow", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    expect(await screen.findByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi50.000 ₫");

    await userEvent.click(screen.getByRole("button", { name: "Sửa" }));
    const form = screen.getByRole("form", { name: "Sửa khoản" });
    expect(screen.getByRole("dialog", { name: "Sửa khoản" })).toBeInTheDocument();
    const amount = within(form).getByLabelText("Số tiền");
    await userEvent.clear(amount);
    await userEvent.type(amount, "80000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Đi lại");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu" }));

    expect(await screen.findByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi80.000 ₫");
    const spent = screen.getByRole("list", { name: "Chi theo danh mục" });
    expect(within(spent).getByText(/Đi lại/).closest("li")).toHaveTextContent("Đi lại 80.000 ₫");
    expect(screen.queryByRole("form", { name: "Sửa khoản" })).not.toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Đã lưu thay đổi.");
  });

  it("deletes an entry only after confirmation, and cancel keeps it", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");

    await userEvent.click(screen.getByRole("button", { name: "Xóa" }));
    await userEvent.click(screen.getByRole("button", { name: "Hủy xóa" }));
    expect(screen.getByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi50.000 ₫");

    await userEvent.click(screen.getByRole("button", { name: "Xóa" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa" }));
    expect(await screen.findByText("Chưa có khoản nào trong tháng này.")).toBeInTheDocument();
    expect(screen.getByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi0 ₫");
  });

  it("puts focus on cancel, so pressing Enter twice does not delete the entry", async () => {
    const backend = fakeBackend({ seed: SEED.slice(0, 1), categoryNames: NAMES });
    render(<ExpensePage />);
    (await screen.findByRole("button", { name: "Xóa" })).focus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByRole("button", { name: "Hủy xóa" })).toHaveFocus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByRole("button", { name: "Xóa" })).toHaveFocus();
    expect(backend.entries).toHaveLength(1);
  });

  it("says so when the entry is already gone", async () => {
    const backend = fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");

    backend.entries.splice(0, 1); // deleted elsewhere
    await userEvent.click(screen.getByRole("button", { name: "Xóa" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("không còn");
    expect(await screen.findByText("Chưa có khoản nào trong tháng này.")).toBeInTheDocument();
  });

  it("renames a category and old entries show the new name", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");

    await goTab("Danh mục");
    await userEvent.click(screen.getByRole("button", { name: "Đổi tên Ăn uống" }));
    const input = screen.getByLabelText("Tên mới của Ăn uống");
    await userEvent.clear(input);
    await userEvent.type(input, "Ăn ngoài");
    await userEvent.click(screen.getByRole("button", { name: "Lưu tên" }));

    await screen.findByRole("button", { name: "Đổi tên Ăn ngoài" });
    await goTab("Tổng quan");
    const list = await screen.findByRole("list", { name: "Các khoản trong tháng" });
    expect(await within(list).findByText("Ăn ngoài")).toBeInTheDocument();
    expect(within(screen.getByRole("list", { name: "Chi theo danh mục" })).getByText(/Ăn ngoài/)).toBeInTheDocument();
  });

  it("explains a rename to a name already taken", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");

    await goTab("Danh mục");
    await userEvent.click(screen.getByRole("button", { name: "Đổi tên Ăn uống" }));
    const input = screen.getByLabelText("Tên mới của Ăn uống");
    await userEvent.clear(input);
    await userEvent.type(input, "đi lại");
    await userEvent.click(screen.getByRole("button", { name: "Lưu tên" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Đã có danh mục này");
  });

  it("archives a category out of the picker but keeps its entries, and unarchives it", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");
    // The picker lives in the add dialog; look at it, then close it again.
    async function pickerHas(name: string) {
      await goTab("Tổng quan");
      await openAdd();
      const picker = within(screen.getByRole("form", { name: "Ghi khoản" })).getByLabelText("Danh mục");
      const has = within(picker).queryByRole("option", { name }) !== null;
      await userEvent.keyboard("{Escape}");
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
      return has;
    }
    expect(await pickerHas("Ăn uống")).toBe(true);

    await goTab("Danh mục");
    await userEvent.click(screen.getByRole("button", { name: "Lưu trữ Ăn uống" }));
    expect(await screen.findByText("(đã lưu trữ)")).toBeInTheDocument();
    expect(await pickerHas("Ăn uống")).toBe(false);
    expect(screen.getByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi50.000 ₫");
    expect(within(screen.getByRole("list", { name: "Các khoản trong tháng" })).getByText("Ăn uống")).toBeInTheDocument();

    await goTab("Danh mục");
    await userEvent.click(screen.getByRole("button", { name: "Bỏ lưu trữ Ăn uống" }));
    await waitFor(async () => expect(await pickerHas("Ăn uống")).toBe(true));
  });

  it("lets an entry in an archived category keep it while editing", async () => {
    fakeBackend({ seed: SEED, categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");
    await goTab("Danh mục");
    await userEvent.click(screen.getByRole("button", { name: "Lưu trữ Ăn uống" }));
    await screen.findByText("(đã lưu trữ)");
    await goTab("Tổng quan");

    await userEvent.click(screen.getByRole("button", { name: "Sửa" }));
    const form = screen.getByRole("form", { name: "Sửa khoản" });
    expect(within(form).getByRole("option", { name: "Ăn uống" })).toBeInTheDocument();
    expect(within(form).queryByRole("option", { name: "Đi lại" })).toBeInTheDocument();
  });

  it("closes the add dialog with Escape and gives focus back to the button", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    const add = screen.getByRole("button", { name: "Thêm khoản" });
    await userEvent.click(add);
    expect(screen.getByRole("dialog", { name: "Thêm khoản" })).toBeInTheDocument();
    expect(screen.getByLabelText("Số tiền")).toHaveFocus();
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(add).toHaveFocus();
  });

  it("opens the add dialog with the n key, but not while typing", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await userEvent.keyboard("n");
    expect(screen.getByRole("dialog", { name: "Thêm khoản" })).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Ghi chú"), "nnn");
    expect(screen.getByLabelText("Ghi chú")).toHaveValue("nnn");
  });

  it("keeps the dialog open for another entry with 'Lưu và thêm tiếp'", async () => {
    fakeBackend({ categoryNames: NAMES });
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await openAdd();
    const form = screen.getByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "20000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Đi lại");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu và thêm tiếp" }));

    expect(await screen.findByRole("list", { name: "Các khoản trong tháng", hidden: true })).toBeInTheDocument();
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(within(form).getByLabelText("Số tiền")).toHaveValue("");
  });

  it("points to the category tab when there is no category yet", async () => {
    fakeBackend();
    render(<ExpensePage />);
    await screen.findByText("Chưa có khoản nào trong tháng này.");
    await openAdd();
    await userEvent.click(screen.getByRole("button", { name: "Tạo danh mục đầu tiên" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByLabelText("Tên danh mục")).toBeInTheDocument();
  });

  it("shows an error banner on a failed load and recovers on retry", async () => {
    let failing = true;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string) => {
        if (failing) return new Response("{}", { status: 500, headers: { "Content-Type": "application/json" } });
        const body = url.endsWith("/summary") ? summaryOf("2026-12", []) : [];
        return new Response(JSON.stringify(body), { status: 200, headers: { "Content-Type": "application/json" } });
      }),
    );
    render(<ExpensePage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được dữ liệu");
    failing = false;
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByLabelText("Tổng của tháng")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("shows a placeholder, not zero totals, while the first load is pending", async () => {
    vi.stubGlobal("fetch", vi.fn(() => new Promise<Response>(() => {})));
    const { container } = render(<ExpensePage />);
    expect(container.querySelector(".skeleton")).toBeInTheDocument();
    expect(screen.queryByLabelText("Tổng của tháng")).not.toBeInTheDocument();
  });
});

describe("budgets and alerts", () => {
  const spend = (amount: string, category: string) => ({
    id: `x-${amount}-${category}`,
    kind: "expense",
    amount,
    currency: "VND",
    date: "2026-12-02",
    categoryId: category,
    categoryName: category,
    note: null,
  });
  const setTotalBudget = async (amount: string) => {
    await userEvent.click(await screen.findByRole("button", { name: /ngân sách$/i }));
    const form = screen.getByRole("form", { name: "Đặt ngân sách" });
    const field = within(form).getByLabelText("Ngân sách cả tháng");
    await userEvent.clear(field);
    if (amount) await userEvent.type(field, amount);
    await userEvent.click(within(form).getByRole("button", { name: "Lưu ngân sách" }));
  };

  it("invites the owner to set a budget and shows no alert before one exists", async () => {
    fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("500000.00", "Ăn uống")] });
    render(<ExpensePage />);
    expect(await screen.findByText(/Chưa đặt ngân sách/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đặt ngân sách" })).toBeInTheDocument();
    expect(screen.queryByRole("status", { name: "Cảnh báo ngân sách" })).not.toBeInTheDocument();
  });

  it("sets a month budget and shows spent, percent and what is left", async () => {
    fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("2500000.00", "Ăn uống")] });
    render(<ExpensePage />);
    await setTotalBudget("10000000");
    const usage = await screen.findByRole("list", { name: "Mức dùng ngân sách" });
    expect(usage).toHaveTextContent("Cả tháng");
    expect(usage).toHaveTextContent("2.500.000 ₫ / 10.000.000 ₫");
    expect(usage).toHaveTextContent("25%");
    expect(usage).toHaveTextContent("Còn lại 7.500.000 ₫");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sửa ngân sách" })).toBeInTheDocument();
  });

  it("sets a category budget next to the month budget, then clears the month one", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống", "Đi lại"], seed: [spend("1000000.00", "Ăn uống")] });
    render(<ExpensePage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đặt ngân sách" }));
    const form = screen.getByRole("form", { name: "Đặt ngân sách" });
    await userEvent.type(within(form).getByLabelText("Ngân sách cả tháng"), "5000000");
    await userEvent.type(within(form).getByLabelText("Ngân sách Ăn uống"), "3000000");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu ngân sách" }));
    const usage = await screen.findByRole("list", { name: "Mức dùng ngân sách" });
    expect(within(usage).getByText("Ăn uống")).toBeInTheDocument();
    expect(usage).toHaveTextContent("33%");
    expect(backend.budget.cats["Ăn uống"]).toBe("3000000.00");

    await setTotalBudget("");
    await waitFor(() => expect(backend.budget.total).toBeUndefined());
    expect(await screen.findByRole("list", { name: "Mức dùng ngân sách" })).not.toHaveTextContent("Cả tháng");
  });

  it("keeps the dialog and the typed value and names the field when the amount is wrong", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"] });
    render(<ExpensePage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đặt ngân sách" }));
    const form = screen.getByRole("form", { name: "Đặt ngân sách" });
    await userEvent.type(within(form).getByLabelText("Ngân sách cả tháng"), "-5");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu ngân sách" }));
    expect(await within(form).findByRole("alert")).toHaveTextContent("Số tiền phải lớn hơn 0");
    expect(within(form).getByLabelText("Ngân sách cả tháng")).toHaveValue("-5");
    expect(within(form).getByLabelText("Ngân sách cả tháng")).toHaveAttribute("aria-invalid", "true");
    expect(backend.budget.total).toBeUndefined();
  });

  it("warns 'Sắp chạm' at 80% and 'Vượt' with the amount over, in words", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("800000.00", "Ăn uống")] });
    backend.budget.total = "1000000.00";
    const { unmount } = render(<ExpensePage />);
    const near = await screen.findByRole("status", { name: "Cảnh báo ngân sách" });
    expect(near).toHaveTextContent("Sắp chạm ngân sách cả tháng");
    expect(near).toHaveTextContent("800.000 ₫ / 1.000.000 ₫ (80%)");
    unmount();

    backend.entries[0].amount = "1150000.00";
    render(<ExpensePage />);
    const over = await screen.findByRole("status", { name: "Cảnh báo ngân sách" });
    expect(over).toHaveTextContent("Vượt ngân sách cả tháng");
    expect(over).toHaveTextContent("vượt 150.000 ₫");
    expect(screen.getByRole("list", { name: "Mức dùng ngân sách" })).toHaveTextContent("Vượt 150.000 ₫");
  });

  it("hides an alert but keeps the usage, and reports the alert count upward", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("900000.00", "Ăn uống")] });
    backend.budget.total = "1000000.00";
    const counts: number[] = [];
    render(<ExpensePage onAlerts={(n) => counts.push(n)} />);
    await screen.findByRole("status", { name: "Cảnh báo ngân sách" });
    await waitFor(() => expect(counts.at(-1)).toBe(1));
    await userEvent.click(screen.getByRole("button", { name: "Ẩn cảnh báo ngân sách cả tháng" }));
    await waitFor(() => expect(screen.queryByRole("status", { name: "Cảnh báo ngân sách" })).not.toBeInTheDocument());
    expect(counts.at(-1)).toBe(0);
    expect(screen.getByRole("list", { name: "Mức dùng ngân sách" })).toHaveTextContent("90%");
  });

  it("still shows the dashboard when the budget request fails", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("50000.00", "Ăn uống")] });
    const inner = (fetch as unknown as typeof backend).getMockImplementation()!;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string, init?: RequestInit) =>
        url.includes("/budgets") ? new Response("{}", { status: 500 }) : inner(url, init),
      ),
    );
    render(<ExpensePage />);
    expect(await screen.findByLabelText("Tổng của tháng")).toHaveTextContent("Tổng chi50.000 ₫");
    expect(screen.queryByRole("button", { name: /ngân sách/i })).not.toBeInTheDocument();
    expect(screen.queryByText("Không tải được dữ liệu, hãy thử lại.")).not.toBeInTheDocument();
  });

  it("shows the month-end forecast and, with a month budget, how far over it will go", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("3000000.00", "Ăn uống")] });
    const inner = (fetch as unknown as typeof backend).getMockImplementation()!;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string, init?: RequestInit) => {
        const res = await inner(url, init);
        if (!url.includes("/budgets") || init?.method) return res;
        const body = await res.json();
        return new Response(
          JSON.stringify({ ...body, forecast: { amount: "9300000.00", overBudget: body.total ? "300000.00" : null } }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }),
    );
    const { unmount } = render(<ExpensePage />);
    const first = await screen.findByText(/Dự báo chi cuối tháng/);
    expect(first.closest("p")).toHaveTextContent("9.300.000 ₫");
    expect(screen.queryByText(/Dự báo vượt ngân sách/)).not.toBeInTheDocument();
    unmount();

    backend.budget.total = "9000000.00";
    render(<ExpensePage />);
    expect(await screen.findByText(/Dự báo vượt ngân sách 300\.000 ₫/)).toBeInTheDocument();
  });

  it("reminds after days without recording, opens the add dialog from it, and not otherwise", async () => {
    const backend = fakeBackend({ categoryNames: ["Ăn uống"], seed: [spend("5000.00", "Ăn uống")] });
    const inner = (fetch as unknown as typeof backend).getMockImplementation()!;
    let days: number | null = 2;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string, init?: RequestInit) => {
        const res = await inner(url, init);
        if (!url.includes("/budgets") || init?.method) return res;
        return new Response(JSON.stringify({ ...(await res.json()), reminder: days ? { days } : null }), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }),
    );
    render(<ExpensePage />);
    expect(await screen.findByText("Bạn chưa ghi khoản nào trong 2 ngày.")).toBeInTheDocument();
    days = null; // the server stops reminding once something is recorded
    const banner = screen.getByText("Bạn chưa ghi khoản nào trong 2 ngày.").closest(".alert") as HTMLElement;
    await userEvent.click(within(banner).getByRole("button", { name: "Thêm khoản" }));
    const form = await screen.findByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "1000");
    await userEvent.selectOptions(within(form).getByLabelText("Danh mục"), "Ăn uống");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));
    await waitFor(() => expect(screen.queryByText(/Bạn chưa ghi khoản nào/)).not.toBeInTheDocument());
  });

  it("shows an unusual-spending alert in words and lets it be hidden", async () => {
    const backend = fakeBackend({ categoryNames: ["Đi lại"], seed: [spend("1200000.00", "Đi lại")] });
    const inner = (fetch as unknown as typeof backend).getMockImplementation()!;
    let hidden = false;
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string, init?: RequestInit) => {
        if (url.includes("/alerts/dismiss")) {
          hidden = JSON.parse(String(init?.body)).level === "unusual";
          return new Response(null, { status: 204 });
        }
        const res = await inner(url, init);
        if (!url.includes("/budgets") || init?.method) return res;
        const alerts = hidden
          ? []
          : [{ scope: "c1", level: "unusual", categoryId: "c1", name: "Đi lại", amount: "500000.00", spent: "1200000.00", percent: 240 }];
        return new Response(JSON.stringify({ ...(await res.json()), alerts }), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }),
    );
    render(<ExpensePage />);
    const alert = await screen.findByRole("status", { name: "Cảnh báo ngân sách" });
    expect(alert).toHaveTextContent("Đi lại cao bất thường: 1.200.000 ₫, thường khoảng 500.000 ₫");
    await userEvent.click(screen.getByRole("button", { name: "Ẩn cảnh báo Đi lại cao bất thường" }));
    await waitFor(() => expect(screen.queryByRole("status", { name: "Cảnh báo ngân sách" })).not.toBeInTheDocument());
  });
});


describe("data changed from outside the page", () => {
  it("is loaded again without leaving the month being viewed", async () => {
    const mock = vi.fn(async (url: string) => {
      const parsed = new URL(url, "http://localhost");
      const month = parsed.searchParams.get("month") ?? "2026-12";
      const body = parsed.pathname === "/api/v1/expense/summary" ? summaryOf(month, []) : [];
      return new Response(JSON.stringify(body), { status: 200, headers: { "Content-Type": "application/json" } });
    });
    vi.stubGlobal("fetch", mock);
    const asked = (month: string) => mock.mock.calls.filter(([url]) => url.includes(`/summary?month=${month}`)).length;

    const page = render(<ExpensePage dataVersion={0} />);
    await userEvent.click(await screen.findByRole("button", { name: "Tháng trước" }));
    await waitFor(() => expect(asked("2026-11")).toBe(1));
    page.rerender(<ExpensePage dataVersion={1} />);
    await waitFor(() => expect(asked("2026-11")).toBe(2));
  });
});
