import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Course, Lesson, Marked } from "./api";
import { CoursesPage, groupByLevel } from "./CoursesPage";
import { previewGapFill } from "./gapFill";
import { cupsMessage } from "./LessonPlayer";
import { LessonForm } from "./manage/LessonForm";

const course = (id: string, title: string, level: string | null, lessonCount = 2, progress: Partial<Course> = {}): Course => ({
  id,
  title,
  level,
  description: null,
  coverUrl: null,
  lessonCount,
  cups: 0,
  doneLessons: 0,
  gradedLessons: 0,
  createdAt: "2026-12-10T00:00:00Z",
  ...progress,
});

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

/** Answers each path from the table; records what was sent. */
function backend(routes: Record<string, unknown>) {
  const sent: { path: string; method: string; body: unknown }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (path: string, init?: RequestInit) => {
      const method = init?.method ?? "GET";
      sent.push({ path, method, body: init?.body ? JSON.parse(String(init.body)) : undefined });
      const answer = routes[`${method} ${path}`];
      return answer === undefined ? json({ detail: "không có" }, 404) : json(answer);
    }),
  );
  return sent;
}

afterEach(() => vi.unstubAllGlobals());

describe("CoursesPage catalog", () => {
  const courses = [
    course("a", "Nghe chép chính tả", "IELTS Nền tảng", 15),
    course("b", "Writing Basic", "IELTS Cơ bản"),
    course("c", "Speaking Basic", "IELTS Cơ bản"),
    course("d", "Tự chọn", null),
  ];

  it("groups courses by level and narrows them by level chip and by search", async () => {
    backend({ "GET /api/v1/course/courses": courses });
    render(<CoursesPage search="" onGo={() => {}} onManage={() => {}} />);

    const basic = await screen.findByRole("region", { name: "IELTS Cơ bản" });
    expect(within(basic).getByText("2 khóa học")).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Khác" })).toBeInTheDocument();
    expect(screen.getByText("15 bài học")).toBeInTheDocument();

    await userEvent.click(within(screen.getByRole("group", { name: "Trình độ" })).getByRole("button", { name: "IELTS Cơ bản" }));
    expect(screen.queryByRole("region", { name: "IELTS Nền tảng" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Writing Basic/ })).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText("Tìm khóa học"), "speak");
    expect(screen.queryByRole("button", { name: /Writing Basic/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Speaking Basic/ })).toBeInTheDocument();
  });

  it("opens a course by putting it in the query", async () => {
    backend({ "GET /api/v1/course/courses": courses });
    const onGo = vi.fn();
    render(<CoursesPage search="" onGo={onGo} onManage={() => {}} />);
    await userEvent.click(await screen.findByRole("button", { name: /Writing Basic/ }));
    expect(onGo).toHaveBeenCalledWith("?course=b");
  });

  it("totals the cups and shows how far each course is", async () => {
    backend({
      "GET /api/v1/course/courses": [
        course("a", "Nghe", "A1", 4, { cups: 5, doneLessons: 2, gradedLessons: 4 }),
        course("b", "Đọc", "A1", 2, { cups: 2, doneLessons: 1, gradedLessons: 1 }),
        course("c", "Chỉ video", "A1", 1),
      ],
    });
    render(<CoursesPage search="" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByText("Tổng số cúp:")).toHaveTextContent("Tổng số cúp: 7");
    expect(screen.getByRole("button", { name: /Nghe/ })).toHaveTextContent("2/4 bài");
    expect(screen.getByRole("button", { name: /Nghe/ })).toHaveTextContent("5 cúp");
    expect(screen.getByRole("button", { name: /Chỉ video/ })).not.toHaveTextContent("/0 bài");
    expect(screen.getByRole("button", { name: /Chỉ video/ })).not.toHaveTextContent("cúp");
  });

  it("puts courses without a level last", () => {
    expect(groupByLevel([course("x", "X", null), course("y", "Y", "A")]).map(([l]) => l)).toEqual(["A", "Khác"]);
  });
});

describe("CoursesPage lessons", () => {
  it("lists the lessons in order with their best score", async () => {
    backend({
      "GET /api/v1/course/courses/k": {
        course: course("k", "Nghe chép", "IELTS Nền tảng"),
        lessons: [
          { id: "l1", position: 1, title: "Bài nghe 1", hasVideo: true, blanks: 3, bestScore: 2, total: 3, attempts: 1, cups: 1 },
          { id: "l2", position: 2, title: "Bài nghe 2", hasVideo: false, blanks: 0, bestScore: null, total: null, attempts: 0, cups: 0 },
        ],
      },
    });
    render(<CoursesPage search="?course=k" onGo={() => {}} onManage={() => {}} />);
    const rows = await screen.findAllByRole("listitem");
    expect(rows[0]).toHaveTextContent("01");
    expect(rows[0]).toHaveTextContent("Video · 3 chỗ trống");
    expect(rows[0]).toHaveTextContent("Điểm cao nhất 2/3");
    expect(within(rows[0]).getByRole("img", { name: "1/3 cúp" })).toBeInTheDocument();
    expect(rows[1]).toHaveTextContent("Chưa có nội dung");
    expect(rows[1]).toHaveTextContent("Chưa làm");
  });
});

describe("LessonPlayer", () => {
  const lesson: Lesson = {
    id: "l1",
    courseId: "k",
    position: 1,
    title: "Part 1",
    videoUrl: "https://files.example/v.mp4",
    exerciseTitle: "Fill in the blanks with what you hear.",
    parts: [
      { text: "I used it to take ", blank: null },
      { text: null, blank: 1 },
      { text: " and ", blank: null },
      { text: null, blank: 2 },
      { text: " it.", blank: null },
    ],
    blanks: 2,
  };
  const marked: Marked = {
    score: 1,
    total: 2,
    cups: 1,
    bestCups: 1,
    improved: true,
    results: [
      { blank: 1, given: "photos", correct: true, answers: ["photos", "pictures"] },
      { blank: 2, given: "lost", correct: false, answers: ["forgot"] },
    ],
  };

  it("plays the video, sends the answers and shows the score with the right answers", async () => {
    const sent = backend({
      "GET /api/v1/course/lessons/l1": lesson,
      "GET /api/v1/course/courses/k": { course: course("k", "K", null), lessons: [] },
      "POST /api/v1/course/lessons/l1/attempts": marked,
    });
    const { container } = render(<CoursesPage search="?course=k&lesson=l1" onGo={() => {}} onManage={() => {}} />);
    await userEvent.type(await screen.findByLabelText("Chỗ trống 1"), "photos");
    await userEvent.type(screen.getByLabelText("Chỗ trống 2"), "lost");
    expect(container.querySelector("video")).toHaveAttribute("src", "https://files.example/v.mp4");

    await userEvent.click(screen.getByRole("button", { name: "Gửi bài →" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Bạn đúng 1/2 chỗ trống. Bạn nhận được 1 cúp.");
    expect(sent.find((s) => s.method === "POST")?.body).toEqual({ answers: ["photos", "lost"] });
    expect(screen.getByText("Đúng")).toBeInTheDocument();
    expect(screen.getByText("Sai · đáp án: forgot")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Làm lại" }));
    expect(screen.getByLabelText("Chỗ trống 1")).toHaveValue("");
  });

  it("offers no hand-in for a lesson without blanks", async () => {
    backend({
      "GET /api/v1/course/lessons/l1": { ...lesson, parts: [{ text: "Just listen.", blank: null }], blanks: 0 },
      "GET /api/v1/course/courses/k": { course: course("k", "K", null), lessons: [] },
    });
    render(<CoursesPage search="?course=k&lesson=l1" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByText("Just listen.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Gửi bài →" })).not.toBeInTheDocument();
  });

  it("leaves the lesson for its course", async () => {
    backend({ "GET /api/v1/course/lessons/l1": lesson, "GET /api/v1/course/courses/k": { course: course("k", "K", null), lessons: [] } });
    const onGo = vi.fn();
    render(<CoursesPage search="?course=k&lesson=l1" onGo={onGo} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    await userEvent.click(screen.getByRole("button", { name: "✕ Thoát" }));
    expect(onGo).toHaveBeenCalledWith("?course=k");
  });
});

describe("cups message", () => {
  it("says what a hand-in earned, and that a worse one keeps the lesson's cups", () => {
    expect(cupsMessage({ bestCups: 2, improved: true })).toBe("Bạn nhận được 2 cúp.");
    expect(cupsMessage({ bestCups: 2, improved: false })).toBe("Bài này vẫn giữ 2 cúp.");
    expect(cupsMessage({ bestCups: 0, improved: false })).toBe("Chưa đủ 50% để nhận cúp, hãy làm lại.");
  });
});

describe("exercise syntax", () => {
  it("previews blanks and their answers, and names what is broken", () => {
    expect(previewGapFill("take [[photos|pictures]] and [[forgot]]")).toEqual({ ok: true, blanks: [["photos", "pictures"], ["forgot"]] });
    expect(previewGapFill("no blanks")).toEqual({ ok: true, blanks: [] });
    expect(previewGapFill("x [[ y")).toMatchObject({ ok: false });
    expect(previewGapFill("x ]] y")).toMatchObject({ ok: false });
    expect(previewGapFill("x [[ | ]] y")).toEqual({ ok: false, error: "Chỗ trống số 1 chưa có đáp án" });
  });

  it("shows the problem in the lesson form while typing", async () => {
    render(<LessonForm submitLabel="Lưu" onSubmit={async () => {}} onCancel={() => {}} />);
    // Typed by paste: user-event reads "[" as the start of a key name.
    await userEvent.click(screen.getByLabelText(/Bài tập điền chỗ trống/));
    await userEvent.paste("I [[am");
    expect(screen.getByText(/chưa đóng/)).toBeInTheDocument();
  });
});
