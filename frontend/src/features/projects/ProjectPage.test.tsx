import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ProjectPage } from "./ProjectPage";

const json = (body: unknown) => new Response(JSON.stringify(body), { headers: { "Content-Type": "application/json" } });

function fakeProject() {
  const sent: unknown[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      if (init?.method === "POST") {
        sent.push(JSON.parse(String(init.body)));
        return json({ id: "new" });
      }
      if (url.includes("/projects")) return json([{ id: "p", name: "Alpha", description: null, createdAt: "" }]);
      if (url.includes("/strategies")) return json([{ id: "s", projectId: "p", title: "SEO", description: null }]);
      if (url.includes("/goals")) return json([{ id: "g", projectId: "p", strategyId: "s", title: "1000 lượt xem", description: null, dueDate: null }]);
      return json([{ id: "a", projectId: "p", name: "Hosting", url: null, username: "me", password: "bi-mat", note: null }]);
    }),
  );
  return sent;
}

const tasks = {
  list: async () => [
    { id: "1", title: "Viết bài", goal: "g", account: "a", done: true },
    { id: "2", title: "Đăng bài", goal: "g", account: null, done: false },
  ],
  add: vi.fn(async () => {}),
  page: () => <p>bảng task</p>,
};

const page = (tab: string, onGo = vi.fn()) =>
  render(<ProjectPage search={`?project=p&tab=${tab}`} onGo={onGo} onConfigure={() => {}} tasks={tasks} dataVersion={0} />);

afterEach(() => vi.unstubAllGlobals());

describe("ProjectPage", () => {
  it("shows a goal's progress from its tasks and opens one of them", async () => {
    fakeProject();
    const onGo = vi.fn();
    page("goals", onGo);
    expect(await screen.findByText("1/2 task xong (50%)")).toBeInTheDocument();
    expect(screen.getByText("Chiến lược: SEO")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đăng bài" }));
    expect(onGo).toHaveBeenCalledWith("?project=p&tab=tasks&task=2");
  });

  it("adds a task under a goal", async () => {
    fakeProject();
    page("goals");
    await userEvent.click(await screen.findByRole("button", { name: "Thêm task cho 1000 lượt xem" }));
    const dialog = screen.getByRole("dialog");
    await userEvent.type(within(dialog).getByRole("textbox", { name: "Tên task" }), "Sửa ảnh");
    await userEvent.click(within(dialog).getByRole("button", { name: "Thêm task" }));
    expect(tasks.add).toHaveBeenCalledWith("p", "g", "Sửa ảnh");
  });

  it("keeps a password covered until asked for", async () => {
    fakeProject();
    page("accounts");
    expect(await screen.findByText("Hosting")).toBeInTheDocument();
    expect(screen.queryByText("bi-mat")).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Hiện mật khẩu của Hosting" }));
    expect(screen.getByText("bi-mat")).toBeInTheDocument();
  });
});
