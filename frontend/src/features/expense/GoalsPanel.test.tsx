import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { IncomeGoalCard } from "./components/budget/IncomeGoalCard";
import { GoalsPanel } from "./components/goals/GoalsPanel";

type Dep = { id: string; amount: string; createdAt: string };
type G = { id: string; name: string; target: string; deadline: string | null; deposits: Dep[] };

const cents = (s: string) => Math.round(Number(s) * 100);
const fixed = (c: number) => (c / 100).toFixed(2);

/** A tiny in-memory backend for goals behind fetch. */
function fakeGoals(seed: G[] = [], opts: { failList?: boolean } = {}) {
  const goals: G[] = seed.map((g) => ({ ...g, deposits: [...g.deposits] }));
  let n = 0;
  const respond = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const view = (g: G) => {
    const saved = g.deposits.reduce((s, d) => s + cents(d.amount), 0);
    const target = cents(g.target);
    return {
      id: g.id,
      name: g.name,
      target: g.target,
      deadline: g.deadline,
      saved: fixed(saved),
      remaining: fixed(Math.max(target - saved, 0)),
      percent: Math.floor((saved * 100) / target),
      completed: saved >= target,
      deposits: g.deposits,
    };
  };
  const amountError = (a: string) =>
    Number(a) > 0 ? null : respond({ detail: "Số tiền phải lớn hơn 0", field: "amount" }, 400);
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/expense/goals") {
      if (method === "GET") return opts.failList ? respond({}, 500) : respond(goals.map(view));
      if (!body.name?.trim()) return respond({ detail: "Cần nhập tên mục tiêu", field: "name" }, 400);
      if (!(Number(body.target) > 0)) return respond({ detail: "Số tiền phải lớn hơn 0", field: "target" }, 400);
      const g: G = { id: `g${++n}`, name: body.name, target: Number(body.target).toFixed(2), deadline: body.deadline ?? null, deposits: [] };
      goals.push(g);
      return respond(view(g), 201);
    }
    const m = path.match(/^\/api\/v1\/expense\/goals\/([^/]+)(?:\/deposits(?:\/([^/]+))?)?$/);
    if (!m) return respond({}, 404);
    const goal = goals.find((g) => g.id === m[1]);
    if (!goal) return respond({ detail: "Mục tiêu không còn tồn tại" }, 404);
    const isDeposit = path.includes("/deposits");
    if (!isDeposit) {
      if (method === "DELETE") {
        goals.splice(goals.indexOf(goal), 1);
        return new Response(null, { status: 204 });
      }
      Object.assign(goal, { name: body.name, target: Number(body.target).toFixed(2), deadline: body.deadline ?? null });
      return respond(view(goal));
    }
    if (method === "POST") {
      const bad = amountError(body.amount);
      if (bad) return bad;
      goal.deposits.unshift({ id: `d${++n}`, amount: Number(body.amount).toFixed(2), createdAt: "2026-12-02T05:00:00Z" });
      return respond(view(goal), 201);
    }
    const dep = goal.deposits.find((d) => d.id === m[2]);
    if (!dep) return respond({ detail: "Khoản đã dành không còn tồn tại" }, 404);
    if (method === "DELETE") goal.deposits.splice(goal.deposits.indexOf(dep), 1);
    else {
      const bad = amountError(body.amount);
      if (bad) return bad;
      dep.amount = Number(body.amount).toFixed(2);
    }
    return respond(view(goal));
  });
  vi.stubGlobal("fetch", fetchMock);
  return Object.assign(fetchMock, { goals });
}

afterEach(() => vi.unstubAllGlobals());

const g = (over: Partial<G> = {}): G => ({ id: "g0", name: "Quỹ du lịch", target: "20000000.00", deadline: null, deposits: [], ...over });
const dep = (id: string, amount: string): Dep => ({ id, amount, createdAt: "2026-12-02T05:00:00Z" });

async function createGoalViaDialog(name: string, target: string, deadline = "") {
  await userEvent.click(screen.getAllByRole("button", { name: /Tạo mục tiêu/ })[0]);
  const form = await screen.findByRole("form", { name: "Tạo mục tiêu" });
  await userEvent.type(within(form).getByLabelText("Tên mục tiêu"), name);
  await userEvent.type(within(form).getByLabelText("Số tiền cần đạt"), target);
  if (deadline) await userEvent.type(within(form).getByLabelText("Hạn"), deadline);
  await userEvent.click(within(form).getByRole("button", { name: "Tạo mục tiêu" }));
}

describe("GoalsPanel", () => {
  it("shows an empty state with a create button, then lists the created goal", async () => {
    fakeGoals();
    render(<GoalsPanel />);
    expect(await screen.findByText("Chưa có mục tiêu nào.")).toBeInTheDocument();
    await createGoalViaDialog("Quỹ du lịch", "20000000", "2027-06-30");
    const list = await screen.findByRole("list", { name: "Các mục tiêu" });
    expect(list).toHaveTextContent("Quỹ du lịch");
    expect(list).toHaveTextContent("Hạn 30/06/2027");
    expect(list).toHaveTextContent("0 ₫ / 20.000.000 ₫ · 0% · còn thiếu 20.000.000 ₫");
    expect(screen.queryByText("Chưa có mục tiêu nào.")).not.toBeInTheDocument();
  });

  it("names the wrong field and keeps what was typed", async () => {
    fakeGoals();
    render(<GoalsPanel />);
    await screen.findByText("Chưa có mục tiêu nào.");
    await createGoalViaDialog("Quỹ", "-5");
    const form = screen.getByRole("form", { name: "Tạo mục tiêu" });
    expect(await within(form).findByRole("alert")).toHaveTextContent("Số tiền phải lớn hơn 0");
    expect(within(form).getByLabelText("Số tiền cần đạt")).toHaveValue("-5");
    expect(within(form).getByLabelText("Tên mục tiêu")).toHaveValue("Quỹ");
  });

  it("adds money set aside and shows saved, percent and what is missing", async () => {
    fakeGoals([g()]);
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Thêm tiền đã dành" }));
    await userEvent.type(screen.getByLabelText("Số tiền"), "3000000");
    await userEvent.click(screen.getByRole("button", { name: "Thêm" }));
    await waitFor(() =>
      expect(screen.getByRole("list", { name: "Các mục tiêu" })).toHaveTextContent("3.000.000 ₫ / 20.000.000 ₫ · 15% · còn thiếu 17.000.000 ₫"),
    );
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("rejects a wrong amount inside the dialog", async () => {
    fakeGoals([g()]);
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Thêm tiền đã dành" }));
    await userEvent.type(screen.getByLabelText("Số tiền"), "0");
    await userEvent.click(screen.getByRole("button", { name: "Thêm" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Số tiền phải lớn hơn 0");
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });

  it("edits and deletes a deposit and the totals follow", async () => {
    fakeGoals([g({ target: "10000.00", deposits: [dep("d1", "3000.00"), dep("d2", "2000.00")] })]);
    render(<GoalsPanel />);
    const list = () => screen.getByRole("list", { name: "Các mục tiêu" });
    await waitFor(() => expect(list()).toHaveTextContent("5.000 ₫ / 10.000 ₫ · 50%"));
    await userEvent.click(screen.getByRole("button", { name: "Sửa khoản 2.000 ₫" }));
    const field = screen.getByLabelText("Số tiền");
    await userEvent.clear(field);
    await userEvent.type(field, "5000");
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(list()).toHaveTextContent("8.000 ₫ / 10.000 ₫ · 80%"));
    await userEvent.click(screen.getByRole("button", { name: "Xóa khoản 3.000 ₫" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa khoản 3.000 ₫" }));
    await waitFor(() => expect(list()).toHaveTextContent("5.000 ₫ / 10.000 ₫ · 50%"));
  });

  it("shows 'Hoàn thành' and the real percentage past 100", async () => {
    fakeGoals([g({ target: "1000.00", deposits: [dep("d1", "1500.00")] })]);
    render(<GoalsPanel />);
    const list = await screen.findByRole("list", { name: "Các mục tiêu" });
    expect(list).toHaveTextContent("Hoàn thành");
    expect(list).toHaveTextContent("1.500 ₫ / 1.000 ₫ · 150%");
    expect(list).not.toHaveTextContent("còn thiếu");
  });

  it("edits a goal's name, target and deadline", async () => {
    fakeGoals([g({ deposits: [dep("d1", "5000000.00")] })]);
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa mục tiêu" }));
    const form = screen.getByRole("form", { name: "Sửa mục tiêu" });
    const target = within(form).getByLabelText("Số tiền cần đạt");
    await userEvent.clear(target);
    await userEvent.type(target, "10000000");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(screen.getByRole("list", { name: "Các mục tiêu" })).toHaveTextContent("5.000.000 ₫ / 10.000.000 ₫ · 50%"));
  });

  it("deletes a goal only after confirming, and cancel keeps it", async () => {
    const backend = fakeGoals([g({ deposits: [dep("d1", "1000.00")] })]);
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa mục tiêu" }));
    expect(screen.getByText(/Xóa mục tiêu và mọi khoản đã dành/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    expect(backend.goals).toHaveLength(1);
    await userEvent.click(screen.getByRole("button", { name: "Xóa mục tiêu" }));
    await userEvent.click(screen.getByRole("button", { name: "Xóa hẳn" }));
    expect(await screen.findByText("Chưa có mục tiêu nào.")).toBeInTheDocument();
    expect(backend.goals).toHaveLength(0);
  });

  it("puts focus on cancel, so pressing Enter twice does not delete the goal", async () => {
    const backend = fakeGoals([g({ deposits: [dep("d1", "1000.00")] })]);
    render(<GoalsPanel />);
    (await screen.findByRole("button", { name: "Xóa mục tiêu" })).focus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByRole("button", { name: "Hủy" })).toHaveFocus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByRole("button", { name: "Xóa mục tiêu" })).toHaveFocus();
    expect(backend.goals).toHaveLength(1);
    expect(backend).not.toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ method: "DELETE" }));
  });

  it("deletes a deposit only after confirming", async () => {
    const backend = fakeGoals([g({ deposits: [dep("d1", "3000.00")] })]);
    render(<GoalsPanel />);
    (await screen.findByRole("button", { name: "Xóa khoản 3.000 ₫" })).focus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByText("Xóa khoản này? Không khôi phục được.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Hủy" })).toHaveFocus();
    await userEvent.keyboard("{Enter}");
    expect(screen.getByRole("button", { name: "Xóa khoản 3.000 ₫" })).toHaveFocus();
    expect(backend.goals[0].deposits).toHaveLength(1);
    await userEvent.click(screen.getByRole("button", { name: "Xóa khoản 3.000 ₫" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa khoản 3.000 ₫" }));
    await waitFor(() => expect(backend.goals[0].deposits).toHaveLength(0));
  });

  it("says so when deleting a goal or a deposit fails, and keeps both", async () => {
    const backend = fakeGoals([g({ deposits: [dep("d1", "1000.00")] })]);
    const working = backend.getMockImplementation()!;
    backend.mockImplementation(async (url, init) => (init?.method === "DELETE" ? new Response("{}", { status: 500 }) : working(url, init)));
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa khoản 1.000 ₫" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa khoản 1.000 ₫" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không xóa được, hãy thử lại.");
    await userEvent.click(screen.getByRole("button", { name: "Xóa mục tiêu" }));
    backend.mockImplementation(async (url, init) => {
      if (init?.method === "DELETE") throw new TypeError("network");
      return working(url, init);
    });
    await userEvent.click(screen.getByRole("button", { name: "Xóa hẳn" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không xóa được, hãy thử lại.");
    expect(backend.goals[0].deposits).toHaveLength(1);
  });

  it("says so and reloads when the goal is already gone", async () => {
    const backend = fakeGoals([g()]);
    render(<GoalsPanel />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa mục tiêu" }));
    backend.goals.length = 0; // deleted elsewhere
    await userEvent.click(screen.getByRole("button", { name: "Xóa hẳn" }));
    expect(await screen.findByText(/không còn nữa/)).toBeInTheDocument();
    expect(await screen.findByText("Chưa có mục tiêu nào.")).toBeInTheDocument();
  });

  it("shows an error with a retry when loading fails", async () => {
    fakeGoals([], { failList: true });
    render(<GoalsPanel />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được mục tiêu");
    expect(screen.queryByText("Chưa có mục tiêu nào.")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });
});

describe("IncomeGoalCard", () => {
  const budgets = (income: unknown) => ({ month: "2026-12", total: null, categories: [], alerts: [], income }) as never;
  const stubPutDelete = () => {
    const mock = vi.fn(async () => new Response(null, { status: 204 }));
    vi.stubGlobal("fetch", mock);
    return mock;
  };

  it("shows earned against the wanted income, in words", () => {
    render(<IncomeGoalCard budgets={budgets({ amount: "15000000.00", earned: "12000000.00", remaining: "3000000.00", percent: 80 })} onChanged={async () => {}} />);
    expect(screen.getByText(/Thu/).closest("p")).toHaveTextContent("Thu 12.000.000 ₫ / 15.000.000 ₫ (80%) · còn thiếu 3.000.000 ₫");
  });

  it("invites setting one when there is none, then saves it", async () => {
    const mock = stubPutDelete();
    const onChanged = vi.fn(async () => {});
    render(<IncomeGoalCard budgets={budgets(null)} onChanged={onChanged} />);
    expect(screen.getByText(/Chưa đặt mục tiêu thu/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đặt mục tiêu thu" }));
    await userEvent.type(screen.getByLabelText("Mức thu mong muốn"), "15000000");
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(onChanged).toHaveBeenCalled());
    expect(mock).toHaveBeenCalledWith("/api/v1/expense/budgets/income?month=2026-12", expect.objectContaining({ method: "PUT" }));
  });

  it("clears the goal when saved empty", async () => {
    const mock = stubPutDelete();
    render(<IncomeGoalCard budgets={budgets({ amount: "1000.00", earned: "0.00", remaining: "1000.00", percent: 0 })} onChanged={async () => {}} />);
    await userEvent.click(screen.getByRole("button", { name: "Sửa mục tiêu thu" }));
    await userEvent.clear(screen.getByLabelText("Mức thu mong muốn"));
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    await waitFor(() => expect(mock).toHaveBeenCalledWith("/api/v1/expense/budgets/income?month=2026-12", expect.objectContaining({ method: "DELETE" })));
  });
});
