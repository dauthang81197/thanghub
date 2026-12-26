import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import App from "./App";

function mockFetch(handler: (url: string, init?: RequestInit) => Response) {
  vi.stubGlobal("fetch", vi.fn(async (url: string, init?: RequestInit) => handler(url, init)));
}
const emptySummary = {
  month: "2026-12",
  totalIncome: "0.00",
  totalExpense: "0.00",
  balance: "0.00",
  expenseByCategory: [],
  incomeByCategory: [],
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

afterEach(() => {
  vi.unstubAllGlobals();
  window.history.pushState({}, "", "/");
});

describe("App", () => {
  it("shows the home page with the user's email once signed in", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    expect(await screen.findByText("Xin chào, Owner")).toBeInTheDocument();
    expect(screen.getByText("owner@example.com")).toBeInTheDocument();
  });


  it("groups Sách and Học tiếng Anh under Học tập and opens the English page", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await screen.findByText("Xin chào, Owner");
    const nav = screen.getByRole("navigation", { name: "Điều hướng chính" });
    expect(within(nav).getByText("Học tập")).toBeInTheDocument();
    expect(within(nav).getByRole("link", { name: "Sách" })).toHaveAttribute("href", "/books");
    await userEvent.click(within(nav).getByRole("link", { name: "Học tiếng Anh" }));
    expect(await screen.findByRole("heading", { name: "Học tiếng Anh" })).toBeInTheDocument();
    expect(within(nav).getByRole("link", { name: "Học tiếng Anh" })).toHaveAttribute("aria-current", "page");
    const tabs = screen.getByRole("group", { name: "Học tập" });
    await userEvent.click(within(tabs).getByRole("button", { name: "Sách" }));
    expect(await screen.findByRole("heading", { name: "Sách" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/books");
  });

  it("opens Flashcard from the Học tập group", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await screen.findByText("Xin chào, Owner");
    const nav = screen.getByRole("navigation", { name: "Điều hướng chính" });
    expect(within(nav).getByRole("link", { name: "Flashcard" })).toHaveAttribute("href", "/flashcards");
    await userEvent.click(within(nav).getByRole("link", { name: "Flashcard" }));
    expect(await screen.findByRole("heading", { name: "Flashcard" })).toBeInTheDocument();
    expect(within(nav).getByRole("link", { name: "Flashcard" })).toHaveAttribute("aria-current", "page");
    expect(window.location.pathname).toBe("/flashcards");
    const tabs = screen.getByRole("group", { name: "Học tập" });
    await userEvent.click(within(tabs).getByRole("button", { name: "Học tiếng Anh" }));
    expect(await screen.findByRole("heading", { name: "Học tiếng Anh" })).toBeInTheDocument();
  });

  it("opens Khóa học from the Học tập group, and Back returns from a course to the list", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.endsWith("/course/courses"))
        return json([{ id: "k", title: "Nghe chép", level: null, description: null, coverUrl: null, parentId: null, childCount: 0, lessonCount: 0, cups: 0, doneParts: 0, gradedParts: 0, createdAt: "2026-12-10T00:00:00Z" }]);
      if (url.endsWith("/course/courses/k"))
        return json({ course: { id: "k", title: "Nghe chép", level: null, description: null, coverUrl: null, parentId: null, childCount: 0, lessonCount: 0, cups: 0, doneParts: 0, gradedParts: 0, createdAt: "2026-12-10T00:00:00Z" }, parent: null, children: [], lessons: [] });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await screen.findByText("Xin chào, Owner");
    const nav = screen.getByRole("navigation", { name: "Điều hướng chính" });
    expect(within(nav).getByRole("link", { name: "Khóa học" })).toHaveAttribute("href", "/courses");
    await userEvent.click(within(nav).getByRole("link", { name: "Khóa học" }));
    expect(await screen.findByRole("heading", { name: "Khóa học" })).toBeInTheDocument();
    expect(within(screen.getByRole("group", { name: "Học tập" })).getByRole("button", { name: "Khóa học" })).toBeInTheDocument();

    await userEvent.click(await screen.findByRole("button", { name: /Nghe chép/ }));
    expect(await screen.findByRole("heading", { name: "Các khóa học" })).toBeInTheDocument();
    expect(window.location.pathname + window.location.search).toBe("/courses?course=k");

    window.history.back();
    expect(await screen.findByRole("heading", { name: "Khóa học" })).toBeInTheDocument();
  });

  it("keeps making courses under Cấu hình, apart from the learning pages", async () => {
    const course = { id: "k", title: "Nghe chép", level: null, description: null, coverUrl: null, parentId: null, childCount: 0, lessonCount: 0, cups: 0, doneParts: 0, gradedParts: 0, createdAt: "2026-12-10T00:00:00Z" };
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.endsWith("/course/courses")) return json([course]);
      if (url.endsWith("/course/courses/k")) return json({ course, parent: null, children: [], lessons: [] });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await screen.findByText("Xin chào, Owner");
    const nav = screen.getByRole("navigation", { name: "Điều hướng chính" });
    expect(within(nav).getByText("Cấu hình")).toBeInTheDocument();
    expect(within(nav).getByRole("link", { name: "Tạo khóa học" })).toHaveAttribute("href", "/config/courses");
    await userEvent.click(within(nav).getByRole("link", { name: "Tạo khóa học" }));
    expect(await screen.findByRole("heading", { name: "Quản lý khóa học" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/config/courses");

    await userEvent.click(await screen.findByRole("button", { name: "Sửa" }));
    expect(window.location.pathname + window.location.search).toBe("/config/courses?course=k");
    window.history.back();
    expect(await screen.findByRole("heading", { name: "Quản lý khóa học" })).toBeInTheDocument();
  });

  it("sends the course page's edit button to the course in Cấu hình", async () => {
    const course = { id: "k", title: "Nghe chép", level: null, description: null, coverUrl: null, parentId: null, childCount: 0, lessonCount: 0, cups: 0, doneParts: 0, gradedParts: 0, createdAt: "2026-12-10T00:00:00Z" };
    window.history.pushState({}, "", "/courses?course=k");
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.endsWith("/course/courses/k")) return json({ course, parent: null, children: [], lessons: [] });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa khóa học" }));
    expect(window.location.pathname + window.location.search).toBe("/config/courses?course=k");
  });

  it("offers Google sign-in when there is no session", async () => {
    mockFetch(() => json({}, 401));
    render(<App />);
    const link = await screen.findByRole("link", { name: "Đăng nhập bằng Google" });
    expect(link).toHaveAttribute("href", "/oauth2/authorization/google");
  });

  it.each([
    ["the network is down", () => { throw new TypeError("network"); }],
    ["the server fails", () => json({}, 502)],
  ])("offers a retry, not the sign-in page, when %s", async (_name, broken) => {
    let down = true;
    mockFetch((url) => {
      if (down) return broken();
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không kết nối được");
    expect(screen.queryByRole("link", { name: "Đăng nhập bằng Google" })).not.toBeInTheDocument();
    down = false;
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByText("Xin chào, Owner")).toBeInTheDocument();
  });

  it("returns to the sign-in page after logging out", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/auth/logout")) return new Response(null, { status: 204 });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await userEvent.click(await screen.findByRole("button", { name: "Đăng xuất" }));
    expect(await screen.findByRole("link", { name: "Đăng nhập bằng Google" })).toBeInTheDocument();
    expect(fetch).toHaveBeenCalledWith("/api/v1/auth/logout", expect.objectContaining({ method: "POST" }));
  });

  it("stays signed in and shows an error when logout fails", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/auth/logout")) return new Response(null, { status: 500 });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await userEvent.click(await screen.findByRole("button", { name: "Đăng xuất" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Đăng xuất không thành công");
    expect(screen.getByRole("button", { name: "Đăng xuất" })).toBeInTheDocument();
  });

  it("explains a failed Google login", async () => {
    window.history.pushState({}, "", "/?error=login_failed");
    mockFetch(() => json({}, 401));
    render(<App />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Đăng nhập không thành công");
    window.history.pushState({}, "", "/");
  });
});

describe("documentation page", () => {
  const signedIn = (url: string) => {
    if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
    if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
    return json(url.endsWith("/summary") ? emptySummary : []);
  };
  afterEach(() => window.history.pushState({}, "", "/"));

  it("opens straight on /documentation and lists the features", async () => {
    window.history.pushState({}, "", "/documentation");
    mockFetch((url) => signedIn(url));
    render(<App />);
    expect(await screen.findByRole("heading", { name: "Tài liệu" })).toBeInTheDocument();
    expect(screen.getByText("Ghi một khoản thu hoặc chi")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: /Ngân sách và cảnh báo/ })).toBeInTheDocument();
  });

  it("is reached from the sidebar and Back returns to the app", async () => {
    mockFetch((url) => signedIn(url));
    render(<App />);
    await userEvent.click(await screen.findByRole("link", { name: "Tài liệu" }));
    expect(await screen.findByRole("heading", { name: "Tài liệu" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/documentation");
    window.history.back();
    expect(await screen.findByRole("heading", { name: "Chi tiêu" })).toBeInTheDocument();
  });
});

describe("budget alert dot", () => {
  it("marks Chi tiêu in the navigation while there is an alert", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.includes("/budgets")) {
        return json({
          month: "2026-12",
          total: { categoryId: null, name: "Cả tháng", archived: false, amount: "1000.00", spent: "900.00", remaining: "100.00", percent: 90 },
          categories: [],
          alerts: [{ scope: "total", level: "near", categoryId: null, name: "Cả tháng", amount: "1000.00", spent: "900.00", percent: 90 }],
        });
      }
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await screen.findAllByRole("link", { name: /Chi tiêu/ });
    // The budgets load after the navigation first shows, so wait for the dot.
    await waitFor(() => {
      const links = screen.getAllByRole("link", { name: /Chi tiêu/ });
      expect(links.length).toBeGreaterThan(0);
      for (const link of links) expect(link).toHaveTextContent("1 cảnh báo ngân sách");
    });
  });

  it("opens the books page from the nav", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    await userEvent.click((await screen.findAllByRole("link", { name: "Sách" }))[0]);
    expect(await screen.findByRole("heading", { name: "Sách" })).toBeInTheDocument();
    expect(await screen.findByText(/Chưa có sách nào/)).toBeInTheDocument();
    expect(window.location.pathname).toBe("/books");
    window.history.pushState({}, "", "/");
  });

  it("opens the calendar from the nav, with the reminder bell on every page", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    expect(await screen.findByRole("button", { name: /Nhắc việc/ })).toBeInTheDocument();
    await userEvent.click(screen.getAllByRole("link", { name: "Lịch" })[0]);
    expect(await screen.findByRole("heading", { name: "Lịch" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/calendar");
    expect(screen.getByRole("button", { name: /Nhắc việc/ })).toBeInTheDocument();
    window.history.pushState({}, "", "/");
  });

  it("goes from a task on the calendar to that task, and Back returns to the month looked at", async () => {
    const now = new Date();
    const today = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(now);
    const next = new Date(Date.UTC(Number(today.slice(0, 4)), Number(today.slice(5, 7)), 15)).toISOString().slice(0, 10);
    const task = { id: "t1", title: "Đặt vé", description: null, status: "s", priority: null, effort: null, type: null, tags: [], start: null, due: { date: next, time: null }, createdAt: "2026-12-01T00:00:00Z" };
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.endsWith("/task/tasks")) return json([task]);
      if (url.endsWith("/task/columns")) return json({ columns: [], hidden: [] });
      if (url.endsWith("/task/options")) return json([{ id: "s", property: "status", name: "Not started", color: "gray", position: 1, done: false }]);
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    window.history.pushState({}, "", "/calendar");
    render(<App />);
    await userEvent.click((await screen.findAllByRole("button", { name: "tháng sau" }, { timeout: 5000 }))[0]);
    const heading = new RegExp(`tháng ${Number(next.slice(5, 7))} năm ${next.slice(0, 4)}`, "i");
    await userEvent.click(await screen.findByRole("button", { name: /^☐ Đặt vé/ }));
    const form = await screen.findByRole("form", { name: "Sửa task" });
    expect(within(form).getByRole("textbox", { name: "Task name" })).toHaveValue("Đặt vé");
    expect(window.location.pathname + window.location.search).toBe("/tasks?task=t1");
    window.history.back();
    expect((await screen.findAllByText(heading)).length).toBeGreaterThan(0);
    expect(window.location.pathname).toBe("/calendar");
    window.history.pushState({}, "", "/");
  });

  it("opens the calendar from the phone tab bar", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    const bar = await screen.findByRole("navigation", { name: "Điều hướng" });
    await userEvent.click(within(bar).getByRole("link", { name: "Lịch" }));
    expect(await screen.findByRole("heading", { name: "Lịch" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/calendar");
  });

  it("opens the task table from the sidebar, and keeps five items on the phone tab bar", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    const bar = await screen.findByRole("navigation", { name: "Điều hướng" });
    const names = within(bar).getAllByRole("link").map((l) => l.textContent);
    expect(names).toEqual(["Chi tiêu", "Task", "Học tập", "Lịch", "Tài khoản"]);
    expect(screen.queryByText("Sắp có")).toBeNull();
    await userEvent.click(screen.getAllByRole("link", { name: "Task" })[0]);
    expect(await screen.findByRole("heading", { name: "Task" })).toBeInTheDocument();
    expect(window.location.pathname).toBe("/tasks");
    await userEvent.click(within(bar).getByRole("link", { name: "Chi tiêu" }));
    await userEvent.click(await screen.findByRole("button", { name: "Kế hoạch chi tiết" }));
    expect(screen.getByRole("button", { name: "‹ Về tổng quan" })).toBeInTheDocument();
    expect(within(bar).getByRole("link", { name: "Chi tiêu" })).toHaveAttribute("aria-current", "page");
    await userEvent.click(screen.getAllByRole("link", { name: "Tài liệu" })[0]);
    expect(await screen.findByText("Ghi và sửa task")).toBeInTheDocument();
    expect(screen.getByText("Sửa giá trị của cột")).toBeInTheDocument();
    expect(screen.getByText("Cột riêng")).toBeInTheDocument();
    expect(screen.getByText("Ẩn và hiện cột")).toBeInTheDocument();
    expect(screen.getByText("Xem theo tuần, ngày và danh sách")).toBeInTheDocument();
    window.history.pushState({}, "", "/");
  });

  it("returns to sign-in and says why when the session runs out", async () => {
    let expired = false;
    mockFetch((url) => {
      if (expired) return json({}, 401);
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    const bar = await screen.findByRole("navigation", { name: "Điều hướng" });
    expired = true;
    await userEvent.click(within(bar).getByRole("link", { name: "Học tập" }));
    expect(await screen.findByRole("link", { name: "Đăng nhập bằng Google" })).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Phiên đã hết hạn, hãy đăng nhập lại.");
  });

  it("lists each project in the menu and opens its task table", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/refresh")) return json({ accessToken: "t" });
      if (url.endsWith("/me")) return json({ email: "owner@example.com", name: "Owner" });
      if (url.endsWith("/project/projects")) return json([{ id: "p", name: "Alpha", description: null, createdAt: "" }]);
      if (url.endsWith("/task/columns")) return json({ columns: [], hidden: [] });
      return json(url.endsWith("/summary") ? emptySummary : []);
    });
    render(<App />);
    const nav = await screen.findByRole("navigation", { name: "Điều hướng chính" });
    const link = await within(nav).findByRole("link", { name: "Alpha" });
    await userEvent.click(link);
    expect(await screen.findByRole("heading", { level: 1, name: "Alpha" })).toBeInTheDocument();
    expect(await screen.findByRole("heading", { level: 2, name: "Task" })).toBeInTheDocument();
    expect(link).toHaveAttribute("aria-current", "page");
    expect(window.location.search).toBe("?project=p");
  });
});
