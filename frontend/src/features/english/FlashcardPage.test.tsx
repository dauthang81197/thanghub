import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { FlashcardPage, shuffled } from "./FlashcardPage";
import { blanked, byPriority, levelOf } from "./recall";

const card = (id: string, word: string, ipa = `/${word}/`) => ({
  id,
  word,
  ipa,
  meaning: `nghĩa của ${word}`,
  example: `I use ${word}.`,
  createdAt: "2026-12-07T10:00:00Z",
  streak: 0,
  rightCount: 0,
  wrongCount: 0,
  answeredAt: null as string | null,
});

function backend(cards: ReturnType<typeof card>[], fail = false) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async () =>
      fail
        ? new Response("{}", { status: 500, headers: { "Content-Type": "application/json" } })
        : new Response(JSON.stringify(cards), { status: 200, headers: { "Content-Type": "application/json" } }),
    ),
  );
}

afterEach(() => vi.unstubAllGlobals());

describe("FlashcardPage", () => {
  it("shows the word and its reading first, and the meaning only after turning the card", async () => {
    backend([card("1", "reluctant"), card("2", "ubiquitous", "")]);
    render(<FlashcardPage />);
    expect(await screen.findByText("reluctant")).toBeInTheDocument();
    expect(screen.getByText("/reluctant/")).toBeInTheDocument();
    expect(screen.getByText("Thẻ 1 / 2")).toBeInTheDocument();
    expect(screen.queryByText("nghĩa của reluctant")).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Lật thẻ" }));
    expect(screen.getByText("nghĩa của reluctant")).toBeInTheDocument();
    expect(screen.getByText("I use reluctant.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Thẻ sau" }));
    expect(screen.getByText("ubiquitous")).toBeInTheDocument();
    expect(screen.getByText("Thẻ 2 / 2")).toBeInTheDocument();
    expect(screen.queryByText("nghĩa của ubiquitous")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thẻ sau" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "Thẻ trước" }));
    expect(screen.getByRole("button", { name: "Thẻ trước" })).toBeDisabled();
  });

  it("reads the word aloud", async () => {
    const speak = vi.fn();
    vi.stubGlobal("speechSynthesis", { speak, cancel: vi.fn() });
    vi.stubGlobal("SpeechSynthesisUtterance", class { constructor(public text: string) {} lang = ""; rate = 1; });
    backend([card("1", "reluctant")]);
    render(<FlashcardPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Nghe phát âm reluctant" }));
    expect(speak.mock.calls[0][0]).toMatchObject({ text: "reluctant", lang: "en-US" });
  });

  it("keeps every card when shuffled and starts again from the first", async () => {
    backend([card("1", "a"), card("2", "b"), card("3", "c")]);
    render(<FlashcardPage />);
    await screen.findByText("Thẻ 1 / 3");
    await userEvent.click(screen.getByRole("button", { name: "Thẻ sau" }));
    await userEvent.click(screen.getByRole("button", { name: "Xáo trộn" }));
    expect(screen.getByText("Thẻ 1 / 3")).toBeInTheDocument();
  });

  it("points to Học tiếng Anh when there is no word yet", async () => {
    backend([]);
    const open = vi.fn();
    render(<FlashcardPage onOpenEnglish={open} />);
    expect(await screen.findByText(/Chưa có từ nào để học/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đến Học tiếng Anh" }));
    expect(open).toHaveBeenCalled();
  });

  it("offers a retry when the cards cannot be loaded", async () => {
    backend([], true);
    render(<FlashcardPage />);
    expect(await screen.findByText("Không tải được các thẻ, hãy thử lại.")).toBeInTheDocument();
  });

  it("shuffles without losing or repeating an item", () => {
    expect(shuffled([1, 2, 3, 4], () => 0).sort()).toEqual([1, 2, 3, 4]);
    expect(shuffled([1, 2, 3], () => 0)).toEqual([2, 3, 1]);
  });
});

/** A server that marks answers the way the real one does for a plain word. */
function practice(cards: ReturnType<typeof card>[]) {
  const typed: [string, string][] = [];
  const json = (body: unknown) => new Response(JSON.stringify(body), { status: 200, headers: { "Content-Type": "application/json" } });
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      if (init?.method !== "POST") return json(cards);
      const id = url.split("/").at(-2)!;
      const { answer } = JSON.parse(String(init.body));
      typed.push([id, answer]);
      const found = cards.find((c) => c.id === id)!;
      return json({ correct: answer === found.word, card: found });
    }),
  );
  return typed;
}

const asked = (word: string) => screen.findByText(`nghĩa của ${word}`);
const type = async (word: string) => {
  await userEvent.type(screen.getByRole("textbox", { name: "Từ tiếng Anh" }), `${word}{Enter}`);
  await screen.findByRole("status");
};
const nextWord = () => userEvent.click(screen.getByRole("button", { name: "Tiếp" }));

describe("typing words back", () => {
  const known = { streak: 3, rightCount: 3, answeredAt: "2026-12-01T00:00:00Z" };
  const forgot = { wrongCount: 2, answeredAt: "2026-12-05T00:00:00Z" };

  it("asks the forgotten word first, hides it, and brings a missed one back", async () => {
    const typed = practice([{ ...card("1", "alpha"), ...known }, card("2", "bravo"), { ...card("3", "charlie"), ...forgot }]);
    render(<FlashcardPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Kiểm tra" }));

    await asked("charlie");
    expect(screen.getByText("I use _____.")).toBeInTheDocument();
    expect(screen.queryByText("charlie")).toBeNull();
    await type("charly");
    expect(screen.getByRole("status")).toHaveTextContent("Chưa đúng, bạn gõ “charly”");
    expect(screen.getByRole("status")).toHaveTextContent("charlie");
    await nextWord();

    await asked("bravo");
    await type("bravo");
    expect(screen.getByRole("status")).toHaveTextContent("Đúng rồi");
    await nextWord();
    await asked("alpha");
    await type("alpha");
    await nextWord();

    await asked("charlie");
    await type("charlie");
    await nextWord();
    expect(screen.getByText("Xong lượt: đúng ngay lần đầu 2/3 từ.")).toBeInTheDocument();
    expect(screen.getByText("Cần ôn thêm: charlie")).toBeInTheDocument();
    expect(typed.map(([id]) => id)).toEqual(["3", "2", "1", "3"]);
  });

  it("shows the answer for a word that will not come to mind", async () => {
    const typed = practice([card("1", "alpha")]);
    render(<FlashcardPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Kiểm tra" }));
    await userEvent.click(screen.getByRole("button", { name: "Không nhớ" }));
    expect(await screen.findByRole("status")).toHaveTextContent(/Đáp án.*alpha/);
    expect(typed).toEqual([["1", ""]]);
  });

  it("reports how well the words are remembered, weakest first", async () => {
    practice([{ ...card("1", "alpha"), ...known }, card("2", "bravo"), { ...card("3", "charlie"), ...forgot }]);
    render(<FlashcardPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Phân tích" }));
    const levels = screen.getByRole("list", { name: "Số từ theo mức nhớ" });
    expect(levels).toHaveTextContent(/1 Chưa nhớ.*1 Chưa kiểm tra.*0 Đang nhớ.*1 Đã nhớ/);
    expect(screen.getByText(/Gõ đúng 60% trong 5 lần trả lời/)).toBeInTheDocument();
    expect(screen.getAllByRole("rowheader").map((r) => r.textContent)).toEqual(["charlie", "bravo", "alpha"]);
  });

  it("ranks and blanks words", () => {
    expect(levelOf({ streak: 1, rightCount: 1, wrongCount: 0, answeredAt: "x" })).toBe("learning");
    const weaker = { streak: 0, rightCount: 0, wrongCount: 5, answeredAt: "b" };
    const weak = { streak: 0, rightCount: 0, wrongCount: 1, answeredAt: "a" };
    expect(byPriority([weak, weaker])).toEqual([weaker, weak]);
    expect(blanked("She walks home.", "walk")).toBe("She _____ home.");
    expect(blanked("I ran home.", "to run (v)")).toBeNull();
  });
});
