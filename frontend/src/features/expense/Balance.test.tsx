import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { BalanceCard } from "./components/dashboard/BalanceCard";

/** Every figure here is made up. */
function backend(balance: unknown) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async () => new Response(JSON.stringify({ balance }), { headers: { "Content-Type": "application/json" } })),
  );
}

afterEach(() => vi.unstubAllGlobals());

describe("balance today", () => {
  it("shows the total, the savings in it and where it starts from", async () => {
    backend({ asOf: "2026-12-10", since: "2026-12-01", recorded: "30000000.00", income: "5000000.00", expense: "4000000.00", total: "31000000.00", savings: "12000000.00", free: "19000000.00" });
    render(<BalanceCard version={0} onPlan={() => {}} />);
    const card = screen.getByRole("region", { name: "Số dư hiện tại" });
    expect(await screen.findByText("31.000.000 ₫")).toBeInTheDocument();
    expect(card).toHaveTextContent("Trong đó tiết kiệm12.000.000 ₫");
    expect(card).toHaveTextContent("Ngoài tiết kiệm19.000.000 ₫");
    expect(card).toHaveTextContent("Mốc ngày 01/12/2026: 30.000.000 ₫");
  });

  it("loads again after a failure", async () => {
    let calls = 0;
    vi.stubGlobal(
      "fetch",
      vi.fn(async () => (++calls === 1 ? new Response("{}", { status: 500 }) : new Response('{"balance":null}'))),
    );
    render(<BalanceCard version={0} onPlan={() => {}} />);
    await userEvent.setup().click(await screen.findByRole("button", { name: "Tải lại số dư" }));
    expect(await screen.findByText(/Chưa có mốc số dư/)).toBeInTheDocument();
  });

  it("asks for a plan when there is no starting balance", async () => {
    backend(null);
    const onPlan = vi.fn();
    render(<BalanceCard version={0} onPlan={onPlan} />);
    await userEvent.setup().click(await screen.findByRole("button", { name: "Lập kế hoạch" }));
    expect(onPlan).toHaveBeenCalled();
  });
});
