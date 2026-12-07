import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { ChatMessage } from "./api";
import { ChatBubble } from "./components/ChatBubble";
import { fitWithin } from "./components/resizeImage";
import * as resize from "./components/resizeImage";

const message = (over: Partial<ChatMessage> = {}): ChatMessage => ({
  id: "m1",
  text: "ăn phở 45k",
  hasImage: false,
  reply: "Bạn xem rồi xác nhận.",
  changes: [
    {
      title: "Ghi khoản mới",
      lines: [
        { label: "Số tiền", before: null, after: "45.000 ₫" },
        { label: "Ghi chú", before: null, after: null },
      ],
    },
  ],
  status: "pending",
  statusNote: null,
  createdAt: "2026-12-04T05:00:00Z",
  ...over,
});

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

type Send = (body: Record<string, string>) => Response | Promise<Response>;

function backend({
  history = [] as ChatMessage[],
  send = ((b) => json(message({ id: b.id }), 201)) as Send,
  settle = (action: string) => json(message({ status: action === "confirm" ? "done" : "cancelled" })),
} = {}) {
  const mock = vi.fn(async (url: string, init?: RequestInit) => {
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/assistant/messages") {
      return init?.method === "POST" ? send(JSON.parse(String(init.body))) : json({ messages: history, hasMore: false });
    }
    const action = /\/(confirm|cancel)$/.exec(path)?.[1];
    if (action) return settle(action);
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

async function openChat(onChanged = vi.fn()) {
  render(<ChatBubble onChanged={onChanged} />);
  await userEvent.click(screen.getByRole("button", { name: "Mở trợ lý" }));
  return screen.getByRole("dialog", { name: "Trợ lý ThangHub" });
}
const type = (text: string) => userEvent.type(screen.getByRole("textbox", { name: "Tin nhắn" }), text);
const photo = () =>
  fireEvent.change(screen.getByTestId("chat-gallery"), { target: { files: [new File(["x"], "bill.jpg", { type: "image/jpeg" })] } });

describe("assistant chat", () => {
  it("opens with a question the page puts to it, ready to change or send", async () => {
    const server = backend();
    const page = render(<ChatBubble onChanged={vi.fn()} />);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    page.rerender(<ChatBubble onChanged={vi.fn()} ask={{ id: 1, text: "Nên tiêu bao nhiêu?" }} />);
    const box = await screen.findByRole("textbox", { name: "Tin nhắn" });
    await waitFor(() => expect(box).toHaveValue("Nên tiêu bao nhiêu?"));
    expect(server.calls("POST", "/messages")).toHaveLength(0);

    // The same question asked again after closing comes back.
    await userEvent.clear(box);
    await userEvent.click(screen.getByRole("button", { name: "Đóng chat" }));
    page.rerender(<ChatBubble onChanged={vi.fn()} ask={{ id: 2, text: "Nên tiêu bao nhiêu?" }} />);
    await waitFor(() => expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveValue("Nên tiêu bao nhiêu?"));
    expect(screen.getByRole("dialog", { name: "Trợ lý ThangHub" })).toBeVisible();
  });

  it("sends on Enter and shows a card that has changed nothing yet", async () => {
    const changed = vi.fn();
    backend();
    const chat = await openChat(changed);
    await type("ăn phở 45k{Enter}");

    expect(await within(chat).findByText("45.000 ₫")).toBeInTheDocument();
    expect(within(chat).getByRole("button", { name: "Xác nhận" })).toBeEnabled();
    expect(within(chat).queryByText("Ghi chú")).not.toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveValue("");
    expect(changed).not.toHaveBeenCalled();
  });

  it("confirming writes and tells the page to reload", async () => {
    const changed = vi.fn();
    const api = backend({ history: [message()] });
    const chat = await openChat(changed);
    await userEvent.click(await within(chat).findByRole("button", { name: "Xác nhận" }));

    expect(await within(chat).findByText("Đã thực hiện")).toBeInTheDocument();
    expect(within(chat).queryByRole("button", { name: "Xác nhận" })).not.toBeInTheDocument();
    expect(api.calls("POST", "/m1/confirm")).toHaveLength(1);
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it("cancelling changes nothing", async () => {
    const changed = vi.fn();
    backend({ history: [message()] });
    const chat = await openChat(changed);
    await userEvent.click(await within(chat).findByRole("button", { name: "Hủy" }));

    expect(await within(chat).findByText(/Đã hủy/)).toBeInTheDocument();
    expect(changed).not.toHaveBeenCalled();
  });

  it("shows old and new values, several changes, and why one failed", async () => {
    const edit = { title: "Sửa khoản", lines: [{ label: "Số tiền", before: "45.000 ₫", after: "50.000 ₫" }] };
    backend({
      history: [message({ changes: [edit, { title: "Xóa khoản", lines: [{ label: "Ghi chú", before: "bún", after: null }] }] })],
      settle: () => json(message({ changes: [edit], status: "failed", statusNote: "Dữ liệu đã đổi." })),
    });
    const chat = await openChat();
    expect(await within(chat).findByText("45.000 ₫")).toBeInTheDocument();
    expect(within(chat).getByText("50.000 ₫")).toBeInTheDocument();
    expect(within(chat).getByText("bún")).toBeInTheDocument();
    await userEvent.click(within(chat).getByRole("button", { name: "Xác nhận 2 thay đổi" }));
    expect(await within(chat).findByText("Dữ liệu đã đổi.")).toBeInTheDocument();
  });

  it("keeps the card and reports when the confirmation answer is lost", async () => {
    const changed = vi.fn();
    backend({ history: [message()], settle: () => json({ detail: "Lỗi máy chủ" }, 500) });
    const chat = await openChat(changed);
    await userEvent.click(await within(chat).findByRole("button", { name: "Xác nhận" }));

    expect(await within(chat).findByText("Lỗi máy chủ")).toBeInTheDocument();
    expect(within(chat).getByRole("button", { name: "Xác nhận" })).toBeEnabled();
    expect(changed).toHaveBeenCalled();
  });

  it("does not send a second request while the first is on its way", async () => {
    let answer: (r: Response) => void = () => {};
    const api = backend({ send: () => new Promise<Response>((r) => (answer = r)) });
    const chat = await openChat();
    await type("ăn phở 45k{Enter}{Enter}");

    expect(within(chat).getByText("Đang đọc…")).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveValue("");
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
    expect(await within(chat).findByText("Bạn xem rồi xác nhận.")).toBeInTheDocument();
    expect(ids[1]).toBe(ids[0]);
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
    photo();
    expect(await screen.findByAltText("Ảnh sắp gửi")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Gửi" }));
    await waitFor(() => expect(sent).toMatchObject({ imageType: "image/jpeg", imageData: "AQID", text: "" }));
  });

  it("holds Send while a photo is still being prepared", async () => {
    let ready: (p: { type: string; data: string }) => void = () => {};
    vi.spyOn(resize, "resizeImage").mockReturnValue(new Promise((r) => (ready = r)));
    const api = backend();
    await openChat();
    photo();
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
    const bubble = screen.getByRole("button", { name: "Mở trợ lý" });
    expect(bubble).toHaveFocus();
    await userEvent.click(bubble);
    expect(screen.getByRole("textbox", { name: "Tin nhắn" })).toHaveFocus();
  });

  it("shrinks a large photo and leaves a small one", () => {
    expect(fitWithin(4032, 3024)).toEqual({ width: 1568, height: 1176 });
    expect(fitWithin(800, 600)).toEqual({ width: 800, height: 600 });
  });
});
