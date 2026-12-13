import { fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Course, Marked, Part } from "./api";
import { CoursesPage, groupByLevel } from "./CoursesPage";
import { previewGapFill } from "./gapFill";
import { cupsMessage } from "./PartPlayer";
import { PartForm } from "./manage/PartForm";

const course = (id: string, title: string, level: string | null, lessonCount = 2, progress: Partial<Course> = {}): Course => ({
  id,
  title,
  level,
  description: null,
  coverUrl: null,
  parentId: null,
  childCount: 0,
  lessonCount,
  cups: 0,
  doneParts: 0,
  gradedParts: 0,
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
        course("a", "Nghe", "A1", 4, { cups: 5, doneParts: 2, gradedParts: 4 }),
        course("b", "Đọc", "A1", 2, { cups: 2, doneParts: 1, gradedParts: 1 }),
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

describe("CoursesPage courses", () => {
  const child = { ...course("k", "Nghe chép", null), parentId: "p" };

  it("shows a parent's child courses and opens one", async () => {
    const top = { ...course("p", "IELTS", "Cơ bản"), childCount: 2, lessonCount: 5 };
    backend({
      "GET /api/v1/course/courses/p": {
        course: top,
        parent: null,
        children: [{ ...child, lessonCount: 3, cups: 2, doneParts: 1, gradedParts: 2 }, { ...course("m", "Đọc hiểu", null), parentId: "p" }],
        lessons: [],
      },
    });
    const onGo = vi.fn();
    render(<CoursesPage search="?course=p" onGo={onGo} onManage={() => {}} />);
    expect(await screen.findByRole("heading", { name: "Các khóa học" })).toBeInTheDocument();
    const card = screen.getByRole("button", { name: /Nghe chép/ });
    expect(card).toHaveTextContent("3 bài học");
    expect(card).toHaveTextContent("1/2 bài");
    expect(screen.getByRole("button", { name: "← Tất cả khóa học" })).toBeInTheDocument();
    await userEvent.click(card);
    expect(onGo).toHaveBeenCalledWith("?course=k");
  });

  it("lists the lessons with their parts, each with its best score, and opens a part", async () => {
    backend({
      "GET /api/v1/course/courses/k": {
        course: child,
        parent: { id: "p", title: "IELTS" },
        children: [],
        lessons: [
          {
            id: "l1",
            position: 1,
            title: "Bài nghe 1",
            documents: [{ id: "d", title: "Slide bài 1", url: "https://drive.google.com/file/d/AAAAAAAAAA/view", driveUrl: "https://drive.google.com/file/d/AAAAAAAAAA/view" }],
            parts: [
              { id: "a", position: 1, title: "Part 1", hasVideo: true, hasPdf: false, blanks: 3, bestScore: 2, total: 3, attempts: 1, cups: 1 },
              { id: "b", position: 2, title: "Part 2", hasVideo: false, hasPdf: false, blanks: 0, bestScore: null, total: null, attempts: 0, cups: 0 },
            ],
          },
          { id: "l2", position: 2, title: "Bài nghe 2", parts: [], documents: [] },
        ],
      },
    });
    const onGo = vi.fn();
    render(<CoursesPage search="?course=k" onGo={onGo} onManage={() => {}} />);
    expect(await screen.findByRole("heading", { name: /Bài nghe 1/ })).toHaveTextContent("01");
    expect(screen.getByRole("button", { name: "← IELTS" })).toBeInTheDocument();
    const one = screen.getByRole("button", { name: /Part 1/ });
    expect(one).toHaveTextContent("Video · 3 chỗ trống");
    expect(one).toHaveTextContent("Điểm cao nhất 2/3");
    expect(within(one).getByRole("img", { name: "1/3 cúp" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Part 2/ })).toHaveTextContent("Chưa có nội dung");
    expect(screen.getByRole("button", { name: /Part 2/ })).toHaveTextContent("Chưa làm");
    expect(screen.getByText("Bài này chưa có part.")).toBeInTheDocument();
    const slide = within(screen.getByRole("list", { name: "Tài liệu của Bài nghe 1" })).getByRole("link", { name: /Slide bài 1/ });
    expect(slide).toHaveAttribute("href", "https://drive.google.com/file/d/AAAAAAAAAA/view");
    expect(slide).toHaveAttribute("target", "_blank");
    await userEvent.click(one);
    expect(onGo).toHaveBeenCalledWith("?course=k&part=a");
  });

  it("goes back to the parent course, or to every course", async () => {
    backend({ "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons: [] } });
    const onGo = vi.fn();
    render(<CoursesPage search="?course=k" onGo={onGo} onManage={() => {}} />);
    await userEvent.click(await screen.findByRole("button", { name: "← IELTS" }));
    expect(onGo).toHaveBeenCalledWith("?course=p");
  });
});

describe("PartPlayer", () => {
  const part: Part = {
    id: "a",
    lessonId: "l1",
    courseId: "k",
    position: 1,
    title: "Part 1",
    videoUrl: "https://files.example/v.mp4",
    driveEmbedUrl: null,
    driveStreamUrl: null,
    driveConnect: false,
    pdfEmbedUrl: null,
    pdfStreamUrl: null,
    pdfUrl: null,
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

  it("plays a Google Drive video in a frame when the part has one", async () => {
    backend({ "GET /api/v1/course/parts/a": { ...part, driveEmbedUrl: "https://drive.google.com/file/d/X1234567890/preview" } });
    const { container } = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    expect(container.querySelector("iframe")).toHaveAttribute("src", "https://drive.google.com/file/d/X1234567890/preview");
    expect(container.querySelector("video")).toBeNull();
  });

  it("shows a Drive PDF through the connected Drive, and asks to connect first when it is not", async () => {
    const pdf = { pdfEmbedUrl: "https://drive.google.com/file/d/P1234567890/preview", pdfUrl: "https://drive.google.com/file/d/P1234567890/view" };
    backend({ "GET /api/v1/course/parts/a": { ...part, ...pdf, pdfStreamUrl: "/api/v1/course/drive/pdf/P1234567890?exp=1&sig=s" } });
    const connected = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    expect(screen.getByTitle("Tài liệu PDF")).toHaveAttribute("src", "/api/v1/course/drive/pdf/P1234567890?exp=1&sig=s");
    connected.unmount();

    backend({ "GET /api/v1/course/parts/a": { ...part, ...pdf, videoUrl: null, driveConnect: true } });
    render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByRole("button", { name: "Kết nối Google Drive" })).toBeInTheDocument();
    expect(screen.queryByTitle("Tài liệu PDF")).toBeNull();
  });

  it("says why a Drive video does not play", async () => {
    const stream = "/api/v1/course/drive/stream/X1234567890?exp=1&sig=s";
    backend({ "GET /api/v1/course/parts/a": { ...part, driveEmbedUrl: "https://drive.google.com/file/d/X1234567890/preview", driveStreamUrl: stream } });
    const { container } = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    vi.stubGlobal("fetch", vi.fn(async () => new Response("", { status: 403 })));
    fireEvent.error(container.querySelector("video") as HTMLVideoElement);
    expect(await screen.findByRole("alert")).toHaveTextContent("Google Drive không cho đọc file này");
  });

  it("shows a PDF beside the video, or alone when the part has no video", async () => {
    const pdf = { pdfEmbedUrl: "https://drive.google.com/file/d/P1234567890/preview", pdfUrl: "https://drive.google.com/file/d/P1234567890/view" };
    backend({ "GET /api/v1/course/parts/a": { ...part, ...pdf } });
    const both = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    expect(both.container.querySelector("video")).toHaveAttribute("src", "https://files.example/v.mp4");
    expect(screen.getByTitle("Tài liệu PDF")).toHaveAttribute("src", pdf.pdfEmbedUrl);
    expect(screen.getByRole("link", { name: "Mở PDF trên Google Drive" })).toHaveAttribute("href", pdf.pdfUrl);
    both.unmount();

    backend({ "GET /api/v1/course/parts/a": { ...part, ...pdf, videoUrl: null, parts: [], blanks: 0, exerciseTitle: null } });
    const only = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByTitle("Tài liệu PDF")).toBeInTheDocument();
    expect(only.container.querySelector("video")).toBeNull();
    expect(screen.queryByText("Part này chưa có video.")).not.toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Tài liệu" })).toBeInTheDocument();
  });

  it("plays a Drive video through the connected Drive", async () => {
    backend({
      "GET /api/v1/course/parts/a": { ...part, driveEmbedUrl: "https://drive.google.com/file/d/X1234567890/preview", driveStreamUrl: "/api/v1/course/drive/stream/X1234567890?exp=1&sig=s" },
    });
    const { container } = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    await screen.findByLabelText("Chỗ trống 1");
    expect(container.querySelector("video")).toHaveAttribute("src", "/api/v1/course/drive/stream/X1234567890?exp=1&sig=s");
    expect(container.querySelector("iframe")).toBeNull();
  });

  it("asks to connect Google Drive before a Drive video plays", async () => {
    backend({
      "GET /api/v1/course/parts/a": { ...part, driveEmbedUrl: "https://drive.google.com/file/d/X1234567890/preview", driveConnect: true },
    });
    const { container } = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByRole("button", { name: "Kết nối Google Drive" })).toBeInTheDocument();
    expect(container.querySelector("iframe")).toBeNull();
    expect(container.querySelector("video")).toBeNull();
  });

  it("plays the video, sends the answers and shows the score with the right answers", async () => {
    const sent = backend({
      "GET /api/v1/course/parts/a": part,
      "POST /api/v1/course/parts/a/attempts": marked,
    });
    const { container } = render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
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

  it("offers no hand-in for a part without blanks", async () => {
    backend({
      "GET /api/v1/course/parts/a": { ...part, parts: [{ text: "Just listen.", blank: null }], blanks: 0 },
    });
    render(<CoursesPage search="?course=k&part=a" onGo={() => {}} onManage={() => {}} />);
    expect(await screen.findByText("Just listen.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Gửi bài →" })).not.toBeInTheDocument();
  });

  it("leaves the part for its course", async () => {
    backend({ "GET /api/v1/course/parts/a": part, "GET /api/v1/course/courses/k": { course: course("k", "K", null), lessons: [] } });
    const onGo = vi.fn();
    render(<CoursesPage search="?course=k&part=a" onGo={onGo} onManage={() => {}} />);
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

  it("fills the exercise from the PDF with the AI, asking before it replaces one", async () => {
    const sent = backend({ "POST /api/v1/course/exercise/generate": { exerciseTitle: "Fill in.", exerciseText: "I [[am]] here." } });
    render(<PartForm submitLabel="Lưu" onSubmit={async () => {}} onCancel={() => {}} />);
    const ai = screen.getByRole("button", { name: "AI tạo đề từ PDF" });
    expect(ai).toBeDisabled();
    await userEvent.type(screen.getByLabelText(/Link PDF Google Drive/), "https://drive.google.com/file/d/X1234567890/view");
    await userEvent.click(ai);
    expect(await screen.findByDisplayValue("I [[am]] here.")).toBeInTheDocument();
    expect(screen.getByDisplayValue("Fill in.")).toBeInTheDocument();
    expect(sent.find((s) => s.method === "POST")?.body).toEqual({ pdfUrl: "https://drive.google.com/file/d/X1234567890/view" });

    await userEvent.click(screen.getByRole("button", { name: "AI tạo đề từ PDF" }));
    expect(screen.getByRole("button", { name: "Thay đề hiện tại bằng đề AI?" })).toBeInTheDocument();
    expect(sent.filter((s) => s.method === "POST")).toHaveLength(1);
  });

  it("shows the problem in the lesson form while typing", async () => {
    render(<PartForm submitLabel="Lưu" onSubmit={async () => {}} onCancel={() => {}} />);
    // Typed by paste: user-event reads "[" as the start of a key name.
    await userEvent.click(screen.getByLabelText(/Bài tập điền chỗ trống/));
    await userEvent.paste("I [[am");
    expect(screen.getByText(/chưa đóng/)).toBeInTheDocument();
  });
});
