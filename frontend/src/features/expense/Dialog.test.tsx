import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { AmountDialog } from "../../shared/ui";
import { ExpensePage } from "./ExpensePage";
import { GoalsPanel } from "./components/goals/GoalsPanel";

afterEach(() => vi.unstubAllGlobals());

const open = (onClose = vi.fn()) => {
  render(<AmountDialog title="Thử" label="Số tiền" submitLabel="Lưu" onSubmit={async () => {}} onClose={onClose} />);
  return onClose;
};
const backdrop = () => screen.getByRole("dialog").parentElement!;

describe("closing a dialog", () => {
  it("closes at once when nothing was changed", async () => {
    const onClose = open();
    await userEvent.click(backdrop());
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("asks before the backdrop or Escape throws away typed text", async () => {
    const onClose = open();
    await userEvent.type(screen.getByLabelText("Số tiền"), "5000");
    await userEvent.click(backdrop());
    expect(screen.getByRole("alert")).toHaveTextContent("Bỏ nội dung đang nhập?");
    expect(screen.getByRole("button", { name: "Tiếp tục nhập" })).toHaveFocus();
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(screen.getByLabelText("Số tiền")).toHaveFocus();
    expect(screen.getByLabelText("Số tiền")).toHaveValue("5000");
    expect(onClose).not.toHaveBeenCalled();
    await userEvent.keyboard("{Escape}");
    await userEvent.click(screen.getByRole("button", { name: "Bỏ nội dung" }));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("does not ask right after 'Lưu và thêm tiếp', but does once typing starts again", async () => {
    const json = (b: unknown) => new Response(JSON.stringify(b), { status: 200, headers: { "Content-Type": "application/json" } });
    vi.stubGlobal("fetch", vi.fn(async (url: string) => {
      if (url.includes("/categories")) return json([{ id: "a", name: "Ăn", archived: false }]);
      if (url.includes("/summary")) return json({ month: "2026-12", totalIncome: "0", totalExpense: "0", balance: "0", expenseByCategory: [], incomeByCategory: [] });
      return json([]);
    }));
    render(<ExpensePage />);
    await screen.findByLabelText("Tổng của tháng");
    await userEvent.click(screen.getByRole("button", { name: "Thêm khoản" }));
    await userEvent.type(screen.getByLabelText("Số tiền"), "5000");
    await userEvent.selectOptions(screen.getByLabelText("Danh mục"), "a");
    await userEvent.click(screen.getByRole("button", { name: "Lưu và thêm tiếp" }));
    await vi.waitFor(() => expect(screen.getByLabelText("Số tiền")).toHaveValue(""));
    await userEvent.keyboard("{Escape}");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Thêm khoản" }));
    await userEvent.click(screen.getByRole("button", { name: "Thu" }));
    await userEvent.keyboard("{Escape}");
    expect(screen.getByRole("button", { name: "Bỏ nội dung" })).toBeInTheDocument();
  });
});

describe("amount preview", () => {
  it("shows the typed amount with separators, and nothing for text it cannot read", async () => {
    open();
    const field = screen.getByLabelText("Số tiền");
    await userEvent.type(field, "10000000");
    expect(screen.getByText("= 10.000.000 ₫")).toBeInTheDocument();
    await userEvent.type(field, "a");
    expect(screen.queryByText(/^= /)).not.toBeInTheDocument();
  });
});

describe("loading states", () => {
  const never = () => vi.stubGlobal("fetch", vi.fn(() => new Promise<Response>(() => {})));

  it("does not claim there are no categories while they are loading", () => {
    never();
    const { container } = render(<ExpensePage tab="categories" />);
    expect(screen.queryByText(/Chưa có danh mục nào/)).not.toBeInTheDocument();
    expect(container.querySelector(".skel")).not.toBeNull();
  });

  it("does not claim there are no categories when loading failed", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => new Response("{}", { status: 500 })));
    render(<ExpensePage tab="categories" />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được dữ liệu");
    expect(screen.queryByText(/Chưa có danh mục nào/)).not.toBeInTheDocument();
  });

  it("shows a placeholder while goals load", () => {
    never();
    const { container } = render(<GoalsPanel />);
    expect(container.querySelector(".skel")).not.toBeNull();
  });
});
