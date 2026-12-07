import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { VocabSection } from "./components/VocabSection";

type Note = { id: string; text: string; status: string; createdAt: string };
type Card = { id: string; word: string; ipa: string; meaning: string; example: string; createdAt: string };

const respond = (body: unknown, status = 200) =>
  new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const card = (id: string, word: string, meaning: string): Card => ({ id, word, ipa: `/${word}/`, meaning, example: `I like ${word}.`, createdAt: "2026-12-07T10:00:00Z" });

/** A small backend: a sent note is processing once, then becomes the given cards (or fails when asked to). */
function fakeBackend(opts: { cards?: Card[]; notes?: Note[]; fail?: boolean } = {}) {
  let cards = [...(opts.cards ?? [])];
  let notes = [...(opts.notes ?? [])];
  let asked = 0;
  const mock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const u = new URL(url, "http://localhost");
    const path = u.pathname;
    if (path.endsWith("/vocab/notes") && method === "GET") {
      asked++;
      notes = notes.map((n) => {
        if (n.status !== "processing" || asked < 2) return n;
        if (opts.fail) return { ...n, status: "failed" };
        cards = [card("c1", "reluctant", "miễn cưỡng"), card("c2", "ubiquitous", "có mặt khắp nơi")];
        return { ...n, status: "done" };
      });
      return respond(notes);
    }
    if (path.endsWith("/vocab/notes") && method === "POST") {
      asked = 0;
      const n = { id: "n1", text: JSON.parse(String(init?.body)).text, status: "processing", createdAt: "2026-12-07T10:00:00Z" };
      notes = [n, ...notes];
      return respond(n, 201);
    }
    if (path.endsWith("/retry")) {
      opts.fail = false;
      asked = 0;
      notes = notes.map((n) => ({ ...n, status: "processing" }));
      return respond(notes[0], 202);
    }
    if (path.endsWith("/vocab/cards") && method === "GET") {
      const q = (u.searchParams.get("q") ?? "").toLowerCase();
      return respond(cards.filter((c) => c.word.toLowerCase().includes(q) || c.meaning.toLowerCase().includes(q)));
    }
    const id = path.split("/").pop();
    if (method === "PATCH") {
      const draft = JSON.parse(String(init?.body));
      if (!String(draft.word).trim()) return respond({ detail: "Từ không được để trống", field: "word" }, 400);
      cards = cards.map((c) => (c.id === id ? { ...c, ...draft } : c));
      return respond(cards.find((c) => c.id === id));
    }
    if (method === "DELETE") {
      cards = cards.filter((c) => c.id !== id);
      return respond(null, 204);
    }
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", mock);
  return mock;
}

afterEach(() => vi.unstubAllGlobals());

describe("VocabSection", () => {
  it("turns a free note into cards that show a word, its meaning and an example", async () => {
    fakeBackend();
    render(<VocabSection pollMs={20} />);
    expect(await screen.findByText(/Chưa có thẻ nào/)).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Từ vựng đã học"), "reluctant, ubiquitous");
    await userEvent.click(screen.getByRole("button", { name: "Tạo thẻ" }));
    const list = await screen.findByRole("list", { name: "Thẻ từ vựng" });
    expect(await within(list).findByText("reluctant")).toBeInTheDocument();
    expect(within(list).getByText("miễn cưỡng")).toBeInTheDocument();
    expect(within(list).getByText("I like reluctant.")).toBeInTheDocument();
    expect(within(list).getByText("/reluctant/")).toBeInTheDocument();
    expect(screen.getByLabelText("Từ vựng đã học")).toHaveValue("");
  });

  it("reads the word aloud in English when the speaker is pressed", async () => {
    const speak = vi.fn();
    const cancel = vi.fn();
    vi.stubGlobal("speechSynthesis", { speak, cancel });
    vi.stubGlobal("SpeechSynthesisUtterance", class { constructor(public text: string) {} lang = ""; rate = 1; });
    fakeBackend({ cards: [card("c1", "reluctant", "miễn cưỡng")] });
    render(<VocabSection />);
    await userEvent.click(await screen.findByRole("button", { name: "Nghe phát âm reluctant" }));
    expect(speak).toHaveBeenCalledTimes(1);
    expect(speak.mock.calls[0][0]).toMatchObject({ text: "reluctant", lang: "en-US" });
  });

  it("shows no speaker when the browser cannot speak, and no reading line for a card without one", async () => {
    vi.stubGlobal("speechSynthesis", undefined);
    fakeBackend({ cards: [{ ...card("c1", "reluctant", "miễn cưỡng"), ipa: "" }] });
    render(<VocabSection />);
    expect(await screen.findByText("miễn cưỡng")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Nghe phát âm/ })).not.toBeInTheDocument();
    expect(screen.queryByText("/reluctant/")).not.toBeInTheDocument();
  });

  it("lets the reading be corrected", async () => {
    fakeBackend({ cards: [card("c1", "reluctant", "miễn cưỡng")] });
    render(<VocabSection />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa thẻ reluctant" }));
    const ipa = screen.getByLabelText("Cách đọc (IPA)");
    await userEvent.clear(ipa);
    await userEvent.type(ipa, "/rɪˈlʌktənt/");
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    expect(await screen.findByText("/rɪˈlʌktənt/")).toBeInTheDocument();
  });

  it("keeps a failed note and offers a retry", async () => {
    fakeBackend({ fail: true });
    render(<VocabSection pollMs={20} />);
    await userEvent.type(await screen.findByLabelText("Từ vựng đã học"), "reluctant");
    await userEvent.click(screen.getByRole("button", { name: "Tạo thẻ" }));
    expect(await screen.findByText("Chưa tạo được thẻ")).toBeInTheDocument();
    expect(screen.getByText("reluctant")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByText("miễn cưỡng")).toBeInTheDocument();
  });

  it("says when a note held no words", async () => {
    fakeBackend({ notes: [{ id: "n9", text: "trời đẹp", status: "empty", createdAt: "2026-12-07T10:00:00Z" }] });
    render(<VocabSection />);
    expect(await screen.findByText("Không tìm thấy từ vựng nào")).toBeInTheDocument();
  });

  it("searches by word or meaning and says when nothing matches", async () => {
    fakeBackend({ cards: [card("c1", "reluctant", "miễn cưỡng"), card("c2", "ubiquitous", "có mặt khắp nơi")] });
    render(<VocabSection />);
    await screen.findByText("ubiquitous");
    await userEvent.type(screen.getByLabelText("Tìm thẻ"), "khắp");
    await waitFor(() => expect(screen.queryByText("reluctant")).not.toBeInTheDocument());
    expect(screen.getByText("ubiquitous")).toBeInTheDocument();
    await userEvent.clear(screen.getByLabelText("Tìm thẻ"));
    await userEvent.type(screen.getByLabelText("Tìm thẻ"), "zzz");
    expect(await screen.findByText("Không có thẻ nào khớp.")).toBeInTheDocument();
  });

  it("edits a card, refusing an empty word with the server's reason", async () => {
    fakeBackend({ cards: [card("c1", "reluctant", "miễn cưỡng")] });
    render(<VocabSection />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa thẻ reluctant" }));
    await userEvent.clear(screen.getByLabelText("Từ"));
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    expect(await screen.findByText("Từ không được để trống")).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Từ"), "reluctant");
    await userEvent.clear(screen.getByLabelText("Nghĩa"));
    await userEvent.type(screen.getByLabelText("Nghĩa"), "ngại");
    await userEvent.click(screen.getByRole("button", { name: "Lưu" }));
    expect(await screen.findByText("ngại")).toBeInTheDocument();
  });

  it("asks before deleting and then removes the card for good", async () => {
    const mock = fakeBackend({ cards: [card("c1", "reluctant", "miễn cưỡng"), card("c2", "ubiquitous", "có mặt khắp nơi")] });
    render(<VocabSection />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa thẻ reluctant" }));
    expect(mock).not.toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ method: "DELETE" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa" }));
    await waitFor(() => expect(screen.queryByText("reluctant")).not.toBeInTheDocument());
    expect(screen.getByText("ubiquitous")).toBeInTheDocument();
  });

  it("offers a retry when the cards cannot be loaded", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => respond({}, 500)));
    render(<VocabSection />);
    expect(await screen.findByText("Không tải được các thẻ, hãy thử lại.")).toBeInTheDocument();
  });
});
