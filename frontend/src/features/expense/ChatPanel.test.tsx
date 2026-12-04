import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { ChatMessage, Entry } from "./api";
import { fitWithin } from "./components/chat/resizeImage";
import * as resize from "./components/chat/resizeImage";
import { ExpensePage } from "./ExpensePage";

const entry: Entry = {
  id: "e1",
  kind: "expense",
  amount: "45000.00",
  currency: "VND",
  date: "2026-12-04",
  categoryId: "c1",
  categoryName: "Ăn uống",
  note: "ăn phở",
};

const message = (over: Partial<ChatMessage> = {}): ChatMessage => ({
  id: "m1",
  text: "ăn phở 45k",
  hasImage: false,
  reply: "Đã ghi 1 khoản. Đã tạo danh mục mới: Ăn uống.",
  entries: [{ id: "e1", entry }],
  createdAt: "2026-12-04T05:00:00Z",
  ...over,
});

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

type Send = (body: Record<string, string>) => Response | Promise<Response>;

function backend({ history = [] as ChatMessage[], send = ((b) => json(message({ id: b.id }), 201)) as Send, gone = false } = {}) {
  const mock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/expense/assistant/messages") {
      return init?.method === "POST" ? send(JSON.parse(String(init.body))) : json({ messages: history, hasMore: false });
    }
    if (path.endsWith("/image")) return new Response(new Blob(["x"]), { status: 200 });
    if (init?.method === "DELETE") return gone ? json({ detail: "Khoản không còn tồn tại" }, 404) : new Response(null, { status: 204 });
    if (init?.method === "PUT") return json({ ...entry, amount: "50000.00" });
    if (path === "/api/v1/categories") return json([{ id: "c1", name: "Ăn uống", archived: false }]);
    if (path === "/api/v1/expense/entries") return json([]);
    if (path === "/api/v1/expense/summary") {
      return json({ month: "2026-12", totalIncome: "0.00", totalExpense: "0.00", balance: "0.00", expenseByCategory: [], incomeByCategory: [] });
    }
    return json({}, 404);
  });
  vi.stubGlobal("fetch", mock);
  const calls = (method: string, part: string) =>
    mock.mock.calls.filter(([url, init]) => (init?.method ?? "GET") === method && url.includes(part));
  return { calls };
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

async function openChat() {
  render(<ExpensePage />);
  await userEvent.click(await screen.findByRole("button", { name: "Mở trợ lý ghi chi tiêu" }));
  return screen.getByRole("dialog", { name: "Trợ lý ghi chi tiêu" });
}
const type = (text: string) => userEvent.type(screen.getByRole("textbox", { name: "Tin nhắn" }), text);

describe("expense chat", () => {
  it("sends on Enter, shows the recorded card and reloads the month", async () => {
    const api = backend();
    const chat = await openChat();
    const before = api.calls("GET", "/summary").length;
    await type("ăn phở 45k{Enter}");

    expect(await within(chat).findByText(/Đã tạo danh mục mới/)).toBeInTheDocument();
    expect(within(chat).getByText(/45\.000/)).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveValue("");
    await waitFor(() => expect(api.calls("GET", "/summary").length).toBeGreaterThan(before));
  });

  it("does not send a second request while the first is on its way", async () => {
    let answer: (r: Response) => void = () => {};
    const api = backend({ send: () => new Promise<Response>((r) => (answer = r)) });
    const chat = await openChat();
    await type("ăn phở 45k{Enter}{Enter}");

    expect(within(chat).getByText("Đang đọc…")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gửi" })).toBeDisabled();
    expect(api.calls("POST", "/assistant")).toHaveLength(1);
    answer(json(message(), 201));
    await waitFor(() => expect(within(chat).queryByText("Đang đọc…")).not.toBeInTheDocument());
  });

  it("keeps a failed message and resends it under the same id", async () => {
    const ids: string[] = [];
    backend({
      send: (b) => {
        ids.push(b.id);
        return ids.length === 1 ? json({ detail: "Trợ lý AI đang không trả lời được, hãy gửi lại sau." }, 502) : json(message({ id: b.id }), 201);
      },
    });
    const chat = await openChat();
    await type("ăn phở 45k{Enter}");

    expect(await within(chat).findByText(/không trả lời được/)).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveValue("ăn phở 45k");
    await userEvent.click(screen.getByRole("button", { name: "Gửi" }));
    expect(await within(chat).findByText(/Đã ghi 1 khoản/)).toBeInTheDocument();
    expect(ids[1]).toBe(ids[0]);
  });

  it("undo deletes the entry and the card says so", async () => {
    const api = backend({ history: [message()] });
    const chat = await openChat();
    await userEvent.click(await within(chat).findByRole("button", { name: "Hoàn tác" }));

    expect(await within(chat).findByText("Khoản đã xóa")).toBeInTheDocument();
    expect(api.calls("DELETE", "/entries/e1")).toHaveLength(1);
  });

  it("undo of an entry already gone marks the card", async () => {
    backend({ history: [message()], gone: true });
    const chat = await openChat();
    await userEvent.click(await within(chat).findByRole("button", { name: "Hoàn tác" }));
    expect(await within(chat).findByText("Khoản đã xóa")).toBeInTheDocument();
  });

  it("shows history, including a deleted entry", async () => {
    backend({ history: [message({ entries: [{ id: "e9", entry: null }] })] });
    const chat = await openChat();
    expect(await within(chat).findByText("ăn phở 45k")).toBeInTheDocument();
    expect(within(chat).getByText("Khoản đã xóa")).toBeInTheDocument();
  });

  it("edits through the page's dialog and the card follows", async () => {
    backend({ history: [message()] });
    const chat = await openChat();
    await userEvent.click(await within(chat).findByRole("button", { name: "Sửa" }));
    const dialog = await screen.findByRole("dialog", { name: "Sửa khoản" });
    await userEvent.click(within(dialog).getByRole("button", { name: "Lưu" }));
    expect(await within(chat).findByText(/50\.000/)).toBeInTheDocument();
  });

  it("sends an attached picture without any text", async () => {
    vi.spyOn(resize, "resizeImage").mockResolvedValue({ type: "image/jpeg", data: "AQID" });
    let sent: Record<string, string> = {};
    backend({
      send: (b) => {
        sent = b;
        return json(message({ id: b.id, text: null }), 201);
      },
    });
    await openChat();
    fireEvent.change(screen.getByTestId("chat-gallery"), { target: { files: [new File(["x"], "bill.jpg", { type: "image/jpeg" })] } });
    expect(await screen.findByAltText("Ảnh sắp gửi")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Gửi" }));
    await waitFor(() => expect(sent).toMatchObject({ imageType: "image/jpeg", imageData: "AQID", text: "" }));
  });

  it("holds Send while a photo is still being prepared", async () => {
    let ready: (p: { type: string; data: string }) => void = () => {};
    vi.spyOn(resize, "resizeImage").mockReturnValue(new Promise((r) => (ready = r)));
    const api = backend();
    await openChat();
    fireEvent.change(screen.getByTestId("chat-gallery"), { target: { files: [new File(["x"], "bill.jpg", { type: "image/jpeg" })] } });
    await type("bill{Enter}");
    expect(screen.getByRole("button", { name: "Gửi" })).toBeDisabled();
    expect(api.calls("POST", "/assistant")).toHaveLength(0);
    ready({ type: "image/jpeg", data: "AQID" });
    await waitFor(() => expect(screen.getByRole("button", { name: "Gửi" })).toBeEnabled());
  });

  it("moves the focus into the chat each time it opens and back when it closes", async () => {
    backend();
    await openChat();
    await userEvent.keyboard("{Escape}");
    const bubble = screen.getByRole("button", { name: "Mở trợ lý ghi chi tiêu" });
    expect(bubble).toHaveFocus();
    await userEvent.click(bubble);
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveFocus();
  });

  it("shrinks a large photo and leaves a small one", () => {
    expect(fitWithin(4032, 3024)).toEqual({ width: 1568, height: 1176 });
    expect(fitWithin(800, 600)).toEqual({ width: 800, height: 600 });
  });
});
