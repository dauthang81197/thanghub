import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import ExpensePage from "./ExpensePage";

type Entry = Record<string, string | null>;

/** A tiny in-memory backend behind fetch. */
function fakeBackend(opts: { rejectEntryWith?: { field: string; detail: string } } = {}) {
  const categories: { id: string; name: string }[] = [];
  const entries: Entry[] = [];
  const respond = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    if (url === "/api/v1/categories" && init?.method === "POST") {
      if (categories.some((c) => c.name.toLowerCase() === body.name.toLowerCase())) {
        return respond({ detail: "Đã có danh mục này", field: "name" }, 409);
      }
      const category = { id: `c${categories.length + 1}`, name: body.name as string };
      categories.push(category);
      return respond(category, 201);
    }
    if (url === "/api/v1/categories") return respond(categories);
    if (url === "/api/v1/expense/entries" && init?.method === "POST") {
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
    if (url === "/api/v1/expense/entries") return respond(entries);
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

    expect(await within(await screen.findByRole("list")).findByText("Thu")).toBeInTheDocument();
  });

  it("names the wrong field when the server rejects an entry", async () => {
    fakeBackend({ rejectEntryWith: { field: "amount", detail: "Số tiền phải lớn hơn 0" } });
    render(<ExpensePage />);
    const form = await screen.findByRole("form", { name: "Ghi khoản" });
    await userEvent.type(within(form).getByLabelText("Số tiền"), "0");
    await userEvent.click(within(form).getByRole("button", { name: "Ghi khoản" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Số tiền: Số tiền phải lớn hơn 0");
    expect(screen.queryByRole("list")).not.toBeInTheDocument();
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
});
