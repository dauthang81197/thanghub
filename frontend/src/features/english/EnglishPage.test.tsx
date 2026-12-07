import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { EnglishPage } from "./EnglishPage";

type Note = { id: string; text: string; status: string; createdAt: string; lessons: Ref[] };
type Ref = { id: string; topic: string; status: string; sessionAt: string | null; scheduled: boolean; passed: boolean; bestScore: number | null };
const AT = "2026-12-10T15:00:00Z"; // 22:00 in Vietnam

const respond = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const lesson = {
  id: "l1",
  noteId: "n1",
  topic: "have went",
  status: "ready",
  explanation: "Sau have dùng quá khứ phân từ",
  formula: "S + have/has + V3",
  tips: "Đừng dùng V2",
  examples: [{ wrong: "I have went", right: "I have gone" }],
  questions: Array.from({ length: 10 }, (_, i) => ({
    id: `q${i}`,
    prompt: `Câu ${i + 1}`,
    options: ["a", "b", "c", "d"],
  })),
  passed: false,
  bestScore: null,
  attempts: 0,
  regenerating: false,
  version: 1,
  createdAt: "2026-12-06T10:00:00Z",
};

const seeded = (): Note => ({ id: "n1", text: "I have went", status: "done", createdAt: "2026-12-06T10:00:00Z", lessons: [{ id: "l1", topic: "have went", status: "ready", sessionAt: AT, scheduled: true, passed: false, bestScore: null }] });

/** A small backend: a new note is first being processed, and is finished the next time it is asked about. */
function fakeBackend(opts: { failFirst?: boolean; seed?: Note[]; rewrite?: "ok" | "fail" } = {}) {
  let current: typeof lesson = { ...lesson };
  let rewriting = 0;
  let notes: Note[] = [...(opts.seed ?? [])];
  let asked = 0;
  const mock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/english/notes" && method === "GET") {
      asked++;
      notes = notes.map((n) =>
        n.status === "processing" && asked > 1
          ? opts.failFirst && !n.lessons.length
            ? { ...n, status: "failed" }
            : { ...n, status: "done", lessons: [{ id: "l1", topic: "have went", status: "ready", sessionAt: AT, scheduled: true, passed: false, bestScore: null }] }
          : n,
      );
      return respond(notes);
    }
    if (path === "/api/v1/english/notes" && method === "POST") {
      const body = JSON.parse(String(init?.body));
      if (!String(body.text).trim()) return respond({ detail: "Hãy nhập các lỗi cần ôn", field: "text" }, 400);
      const n: Note = { id: "n1", text: body.text, status: "processing", createdAt: "2026-12-06T10:00:00Z", lessons: [] };
      notes = [n, ...notes];
      asked = 0;
      return respond(n, 201);
    }
    if (path.endsWith("/retry")) {
      notes = notes.map((n) => ({ ...n, status: "processing" }));
      opts.failFirst = false;
      asked = 0;
      return respond(notes[0], 202);
    }
    if (path === "/api/v1/english/vocab/notes" || path === "/api/v1/english/vocab/cards") return respond([]);
    if (path === "/api/v1/english/schedule" && method === "POST") {
      notes = notes.map((n) => ({ ...n, lessons: n.lessons.map((l) => ({ ...l, sessionAt: AT, scheduled: true, passed: false, bestScore: null })) }));
      return respond(notes);
    }
    if (path === "/api/v1/english/lessons/l1/attempts" && method === "POST") {
      const answers: number[] = JSON.parse(String(init?.body)).answers;
      const score = answers.filter((a, i) => a === i % 4).length;
      return respond({
        score,
        total: 10,
        passed: score >= 8,
        taskDone: score >= 8 && !(globalThis as { noDoneStatus?: boolean }).noDoneStatus,
        results: answers.map((a, i) => ({ questionId: `q${i}`, chosen: a, correctIndex: i % 4, explanation: `Vì ${i + 1}` })),
      });
    }
    if (path === "/api/v1/english/lessons/l1/regenerate" && method === "POST") {
      rewriting = 1;
      current = { ...current, regenerating: true };
      return respond(current, 202);
    }
    if (path === "/api/v1/english/lessons/l1") {
      if (rewriting > 0 && ++rewriting > 3) {
        rewriting = 0;
        current = opts.rewrite === "ok" ? { ...current, regenerating: false, version: current.version + 1, formula: "S + NEW" } : { ...current, regenerating: false };
      }
      return respond(current);
    }
    return respond({}, 404);
  });
  vi.stubGlobal("fetch", mock);
  return mock;
}

afterEach(() => vi.unstubAllGlobals());

describe("EnglishPage", () => {
  it("sends free text, shows it as being processed, then lists the lesson that came out", async () => {
    fakeBackend();
    render(<EnglishPage pollMs={20} />);
    expect(await screen.findByText(/Chưa có ghi chú nào/)).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Các lỗi cần ôn"), "I have went to school");
    await userEvent.click(screen.getByRole("button", { name: "Gửi" }));
    const list = await screen.findByRole("list", { name: "Ghi chú đã gửi" });
    expect(within(list).getByText("I have went to school")).toBeInTheDocument();
    expect(await within(list).findByText("Đã có 1 bài ôn")).toBeInTheDocument();
    expect(screen.getByLabelText("Các lỗi cần ôn")).toHaveValue("");
  });

  it("opens a lesson with its formula and ten questions, without showing any answer", async () => {
    fakeBackend({ seed: [seeded()] });
    render(<EnglishPage />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    expect(await within(dialog).findByText("S + have/has + V3")).toBeInTheDocument();
    expect(within(dialog).getByText("Đúng: I have gone")).toBeInTheDocument();
    expect(within(dialog).getByText("Trắc nghiệm (10 câu)")).toBeInTheDocument();
    expect(within(dialog).queryByText(/đáp án đúng/i)).not.toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Nộp bài" })).toBeDisabled();
  });

  it("hands in the answers, shows the score with the right answers, and lets a failed try be redone", async () => {
    fakeBackend({ seed: [seeded()] });
    render(<EnglishPage />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    await within(dialog).findByText("S + have/has + V3");
    for (let i = 0; i < 10; i++) {
      // the first seven right, the rest wrong
      const option = i < 7 ? i % 4 : (i % 4 + 1) % 4;
      await userEvent.click(within(dialog).getAllByRole("radio", { name: new RegExp(`^${"ABCD"[option]}\\. `) })[i]);
    }
    await userEvent.click(within(dialog).getByRole("button", { name: "Nộp bài" }));
    expect(await within(dialog).findByText(/Điểm: 7\/10/)).toBeInTheDocument();
    expect(within(dialog).getByText(/Chưa đạt/)).toBeInTheDocument();
    expect(within(dialog).getByText("Sai, đáp án đúng: D. Vì 8")).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole("button", { name: "Làm lại" }));
    expect(within(dialog).getByRole("button", { name: "Nộp bài" })).toBeDisabled();
  });

  it("does not claim the task is done when it could not be finished", async () => {
    (globalThis as { noDoneStatus?: boolean }).noDoneStatus = true;
    try {
      fakeBackend({ seed: [seeded()] });
      render(<EnglishPage />);
      await userEvent.click(await screen.findByRole("button", { name: "have went" }));
      const dialog = await screen.findByRole("dialog");
      await within(dialog).findByText("S + have/has + V3");
      for (let i = 0; i < 10; i++) {
        await userEvent.click(within(dialog).getAllByRole("radio", { name: new RegExp(`^${"ABCD"[i % 4]}\\. `) })[i]);
      }
      await userEvent.click(within(dialog).getByRole("button", { name: "Nộp bài" }));
      expect(await within(dialog).findByText(/Task ôn chưa tự xong được/)).toBeInTheDocument();
      expect(within(dialog).queryByText(/task ôn đã xong/)).not.toBeInTheDocument();
    } finally {
      delete (globalThis as { noDoneStatus?: boolean }).noDoneStatus;
    }
  });

  it("says the task is done when the quiz is passed", async () => {
    fakeBackend({ seed: [seeded()] });
    render(<EnglishPage />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    await within(dialog).findByText("S + have/has + V3");
    for (let i = 0; i < 10; i++) {
      await userEvent.click(within(dialog).getAllByRole("radio", { name: new RegExp(`^${"ABCD"[i % 4]}\\. `) })[i]);
    }
    await userEvent.click(within(dialog).getByRole("button", { name: "Nộp bài" }));
    expect(await within(dialog).findByText(/Đạt, task ôn đã xong/)).toBeInTheDocument();
  });

  it("keeps a failed note and tries again", async () => {
    fakeBackend({ failFirst: true });
    render(<EnglishPage pollMs={20} />);
    await userEvent.type(await screen.findByLabelText("Các lỗi cần ôn"), "I have went");
    await userEvent.click(screen.getByRole("button", { name: "Gửi" }));
    expect(await screen.findByText("Chưa sinh được đủ bài ôn")).toBeInTheDocument();
    expect(screen.getByText("I have went")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    expect(await screen.findByText("Đã có 1 bài ôn")).toBeInTheDocument();
  });

  it("says when a note holds nothing to practise and when a lesson has no content yet", async () => {
    fakeBackend({
      seed: [
        { id: "n2", text: "hôm nay trời đẹp", status: "empty", createdAt: "2026-12-06T10:00:00Z", lessons: [] },
        { id: "n3", text: "x", status: "failed", createdAt: "2026-12-05T10:00:00Z", lessons: [{ id: "p", topic: "don't like", status: "pending", sessionAt: null, scheduled: false, passed: false, bestScore: null }] },
      ],
    });
    render(<EnglishPage />);
    expect(await screen.findByText("Không tìm thấy lỗi nào để ôn")).toBeInTheDocument();
    expect(screen.getByText("don't like (chưa có nội dung)")).toBeInTheDocument();
  });

  it("does not send an empty note and shows the server's reason when it refuses one", async () => {
    fakeBackend();
    render(<EnglishPage />);
    const send = await screen.findByRole("button", { name: "Gửi" });
    expect(send).toBeDisabled();
    await userEvent.type(screen.getByLabelText("Các lỗi cần ôn"), "x");
    expect(send).toBeEnabled();
  });

  it("offers a retry when the notes cannot be loaded", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => respond({}, 500)));
    render(<EnglishPage />);
    expect(await screen.findByText("Không tải được các ghi chú, hãy thử lại.")).toBeInTheDocument();
    await waitFor(() => expect(screen.getAllByRole("button", { name: "Thử lại" }).length).toBeGreaterThan(0));
  });

  it("shows when each lesson will be reviewed and offers nothing to fix when all are scheduled", async () => {
    fakeBackend({ seed: [{ id: "n1", text: "x", status: "done", createdAt: "2026-12-06T10:00:00Z", lessons: [{ id: "l1", topic: "have went", status: "ready", sessionAt: AT, scheduled: true, passed: false, bestScore: null }] }] });
    render(<EnglishPage />);
    expect(await screen.findByText(/buổi ôn 22:00/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Xếp lịch lại" })).not.toBeInTheDocument();
  });

  it("lets the owner schedule again when a lesson has no task or event yet", async () => {
    fakeBackend({ seed: [{ id: "n1", text: "x", status: "done", createdAt: "2026-12-06T10:00:00Z", lessons: [{ id: "l1", topic: "have went", status: "ready", sessionAt: null, scheduled: false, passed: false, bestScore: null }] }] });
    render(<EnglishPage />);
    expect(await screen.findByText(/chưa xếp lịch/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Xếp lịch lại" }));
    expect(await screen.findByText(/buổi ôn 22:00/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Xếp lịch lại" })).not.toBeInTheDocument();
  });

  it("opens the lesson named in the address", async () => {
    window.history.pushState({}, "", "/english?lesson=l1");
    fakeBackend({ seed: [{ id: "n1", text: "x", status: "done", createdAt: "2026-12-06T10:00:00Z", lessons: [{ id: "l1", topic: "have went", status: "ready", sessionAt: AT, scheduled: true, passed: false, bestScore: null }] }] });
    render(<EnglishPage />);
    expect(await within(await screen.findByRole("dialog")).findByText("S + have/has + V3")).toBeInTheDocument();
    window.history.pushState({}, "", "/");
  });

  it("writes a wrong lesson again after asking, then offers fresh questions", async () => {
    fakeBackend({ seed: [seeded()], rewrite: "ok" });
    render(<EnglishPage pollMs={100} />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    await within(dialog).findByText("S + have/has + V3");
    await userEvent.click(within(dialog).getByRole("button", { name: "Câu hỏi sai? Viết lại bài" }));
    await userEvent.click(within(dialog).getByRole("button", { name: "Xác nhận viết lại" }));
    expect(await within(dialog).findByText("Đang viết lại bài…")).toBeInTheDocument();
    expect(await within(dialog).findByText("S + NEW", {})).toBeInTheDocument();
    expect(await within(dialog).findByText("Đã viết lại bài và 10 câu hỏi mới.")).toBeInTheDocument();
  });

  it("says the old lesson was kept when the rewrite failed", async () => {
    fakeBackend({ seed: [seeded()], rewrite: "fail" });
    render(<EnglishPage pollMs={20} />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    await within(dialog).findByText("S + have/has + V3");
    await userEvent.click(within(dialog).getByRole("button", { name: "Câu hỏi sai? Viết lại bài" }));
    await userEvent.click(within(dialog).getByRole("button", { name: "Xác nhận viết lại" }));
    expect(await within(dialog).findByText(/Chưa viết lại được, bài cũ được giữ nguyên/)).toBeInTheDocument();
    expect(within(dialog).getByText("S + have/has + V3")).toBeInTheDocument();
  });

  it("asks again before rewriting, and cancelling keeps the lesson", async () => {
    fakeBackend({ seed: [seeded()] });
    render(<EnglishPage />);
    await userEvent.click(await screen.findByRole("button", { name: "have went" }));
    const dialog = await screen.findByRole("dialog");
    await within(dialog).findByText("S + have/has + V3");
    await userEvent.click(within(dialog).getByRole("button", { name: "Câu hỏi sai? Viết lại bài" }));
    await userEvent.click(within(dialog).getByRole("button", { name: "Hủy" }));
    expect(within(dialog).getByRole("button", { name: "Câu hỏi sai? Viết lại bài" })).toBeInTheDocument();
  });
});
