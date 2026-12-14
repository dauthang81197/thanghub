import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Course, CourseDetail, LessonRow } from "./api";
import { CourseAdminPage } from "./CourseAdminPage";
import { quickTitles } from "./manage/ManageLessons";

const course = (id: string, title: string, parentId: string | null): Course => ({
  id,
  parentId,
  subjectId: parentId ? null : "s1",
  title,
  level: parentId ? null : "IELTS",
  description: null,
  coverUrl: null,
  childCount: 0,
  lessonCount: 0,
  cups: 0,
  doneParts: 0,
  gradedParts: 0,
  createdAt: "2026-12-13T00:00:00Z",
});

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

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

describe("CourseAdminPage", () => {
  it("lists the parent courses and opens one", async () => {
    backend({ "GET /api/v1/course/courses": [{ ...course("p", "IELTS", null), childCount: 2, lessonCount: 5 }] });
    const onGo = vi.fn();
    render(<CourseAdminPage search="" onGo={onGo} />);
    const row = (await screen.findByText("IELTS")).closest("li")!;
    expect(row).toHaveTextContent("2 khóa học con");
    await userEvent.click(within(row).getByRole("button", { name: "Sửa" }));
    expect(onGo).toHaveBeenCalledWith("?course=p");
  });

  it("adds, renames and removes subjects, and picks one for a new course", async () => {
    const subjects = [
      { id: "s1", name: "Tiếng Anh TOEIC", courseCount: 1 },
      { id: "s2", name: "Toán", courseCount: 0 },
    ];
    const sent = backend({
      "GET /api/v1/course/subjects": subjects,
      "GET /api/v1/course/courses": [course("p", "Part 5", null)],
      "POST /api/v1/course/subjects": { id: "s3", name: "Lý", courseCount: 0 },
      "PUT /api/v1/course/subjects/s2": { id: "s2", name: "Toán cao cấp", courseCount: 0 },
      "DELETE /api/v1/course/subjects/s2": {},
      "POST /api/v1/course/courses": course("n", "Giải tích", null),
    });
    render(<CourseAdminPage search="" onGo={() => {}} />);
    expect(await screen.findByText("Tiếng Anh TOEIC")).toBeInTheDocument();
    expect(screen.getByText("Tiếng Anh TOEIC · IELTS · 0 khóa học con · 0 bài học")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Thêm môn học" }));
    await userEvent.type(screen.getByLabelText("Tên môn học"), "Lý");
    await userEvent.click(within(screen.getByRole("form", { name: "Môn học" })).getByRole("button", { name: "Thêm môn học" }));
    expect(sent.find((s) => s.method === "POST" && s.path.endsWith("/subjects"))?.body).toEqual({ name: "Lý" });

    await userEvent.click(screen.getByRole("button", { name: "Đổi tên môn Toán" }));
    await userEvent.clear(screen.getByLabelText("Tên môn học"));
    await userEvent.type(screen.getByLabelText("Tên môn học"), "Toán cao cấp");
    await userEvent.click(within(screen.getByRole("form", { name: "Môn học" })).getByRole("button", { name: "Lưu" }));
    expect(sent.find((s) => s.method === "PUT")?.body).toEqual({ name: "Toán cao cấp" });

    await userEvent.click(screen.getByRole("button", { name: "Xóa môn Toán" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa môn Toán" }));
    expect(sent.some((s) => s.method === "DELETE" && s.path.endsWith("/subjects/s2"))).toBe(true);

    await userEvent.click(screen.getByRole("button", { name: "Tạo khóa học" }));
    await userEvent.type(screen.getByLabelText("Tên khóa học"), "Giải tích");
    await userEvent.selectOptions(screen.getByLabelText("Môn học"), "s2");
    await userEvent.click(within(screen.getByRole("form", { name: "Khóa học" })).getByRole("button", { name: "Tạo khóa học" }));
    expect(sent.find((s) => s.method === "POST" && s.path.endsWith("/courses"))?.body).toMatchObject({ title: "Giải tích", subjectId: "s2" });
  });

  it("adds a child course under a parent, without a level, and opens it", async () => {
    const top = course("p", "IELTS", null);
    const detail: CourseDetail = { course: top, parent: null, children: [course("k", "Nghe", "p")], lessons: [] };
    const sent = backend({
      "GET /api/v1/course/courses/p": detail,
      "GET /api/v1/course/courses": [top],
      "POST /api/v1/course/courses": course("n", "Đọc", "p"),
    });
    const onGo = vi.fn();
    render(<CourseAdminPage search="?course=p" onGo={onGo} />);
    expect(await screen.findByRole("heading", { name: "Khóa học con" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Sửa Nghe" }));
    expect(onGo).toHaveBeenCalledWith("?course=k");

    await userEvent.click(screen.getByRole("button", { name: "Thêm khóa học con" }));
    expect(screen.queryByLabelText(/Trình độ/)).not.toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Tên khóa học"), "Đọc");
    await userEvent.click(screen.getByRole("button", { name: "Thêm khóa học con", hidden: false }));
    expect(sent.find((s) => s.method === "POST")?.body).toMatchObject({ title: "Đọc", parentId: "p" });
  });

  const lessons: LessonRow[] = [
    {
      id: "l1",
      position: 1,
      title: "Bài 1",
      documents: [],
      parts: [
        { id: "a", position: 1, title: "Part A", hasVideo: true, hasPdf: false, blanks: 2, bestScore: null, total: null, attempts: 0, cups: 0 },
        { id: "b", position: 2, title: "Part B", hasVideo: false, hasPdf: false, blanks: 0, bestScore: null, total: null, attempts: 0, cups: 0 },
      ],
    },
    { id: "l2", position: 2, title: "Bài 2", parts: [], documents: [] },
  ];

  it("lets the owner order parts and lessons, and add a lesson or a part", async () => {
    const child = course("k", "Nghe", "p");
    const sent = backend({
      "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons } satisfies CourseDetail,
      "GET /api/v1/course/courses": [],
      "PUT /api/v1/course/lessons/l1/order": [],
      "PUT /api/v1/course/courses/k/order": [],
      "POST /api/v1/course/courses/k/lessons": lessons[1],
      "POST /api/v1/course/lessons/l2/parts": { id: "c", lessonId: "l2", position: 1, title: "Part C" },
    });
    render(<CourseAdminPage search="?course=k" onGo={() => {}} />);
    expect(await screen.findByText(/Part A/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "← IELTS" })).toBeInTheDocument();
    expect(screen.getByText("Video · 2 chỗ trống")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Đưa Part A xuống" }));
    expect(sent.find((s) => s.method === "PUT" && s.path.endsWith("/lessons/l1/order"))?.body).toEqual({ partIds: ["b", "a"] });
    await userEvent.click(screen.getByRole("button", { name: "Đưa bài Bài 1 xuống" }));
    expect(sent.find((s) => s.method === "PUT" && s.path.endsWith("/courses/k/order"))?.body).toEqual({ lessonIds: ["l2", "l1"] });

    await userEvent.click(screen.getByRole("button", { name: "Thêm bài học" }));
    await userEvent.type(screen.getByLabelText("Tên bài học"), "Bài 3");
    await userEvent.click(within(screen.getByRole("form", { name: "Bài học" })).getByRole("button", { name: "Thêm bài học" }));
    expect(sent.find((s) => s.path.endsWith("/courses/k/lessons"))?.body).toEqual({ title: "Bài 3" });

    await userEvent.click(screen.getByRole("button", { name: "Thêm part vào Bài 2" }));
    await userEvent.type(screen.getByLabelText("Tên part"), "Part C");
    await userEvent.click(within(screen.getByRole("form", { name: "Part" })).getByRole("button", { name: "Thêm part" }));
    expect(sent.find((s) => s.path.endsWith("/lessons/l2/parts"))?.body).toMatchObject({ title: "Part C" });
  });

  it("adds many lessons at once from a pasted list, without the leading Lesson number", async () => {
    const child = course("k", "Nghe", "p");
    const sent = backend({
      "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons } satisfies CourseDetail,
      "GET /api/v1/course/courses": [],
      "POST /api/v1/course/courses/k/lessons/bulk": [],
    });
    render(<CourseAdminPage search="?course=k" onGo={() => {}} />);
    await userEvent.click(await screen.findByRole("button", { name: "Thêm nhanh nhiều bài" }));
    const form = screen.getByRole("form", { name: "Thêm nhanh nhiều bài" });
    await userEvent.click(within(form).getByLabelText("Mỗi dòng một bài học"));
    await userEvent.paste("Lesson 2 Danh từ\n\nLesson 3 Mind map 1\nMini Test\nZ.Final test");
    expect(within(form).getByRole("status")).toHaveTextContent("Sẽ thêm 4 bài: Danh từ, Mind map 1, Mini Test…");
    await userEvent.click(within(form).getByRole("button", { name: "Thêm 4 bài" }));
    expect(sent.find((s) => s.path.endsWith("/courses/k/lessons/bulk"))?.body).toEqual({
      titles: ["Danh từ", "Mind map 1", "Mini Test", "Z.Final test"],
    });
  });

  it("adds many parts to a lesson at once from a pasted list, without the leading Part number", async () => {
    const child = course("k", "Nghe", "p");
    const sent = backend({
      "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons } satisfies CourseDetail,
      "GET /api/v1/course/courses": [],
      "POST /api/v1/course/lessons/l2/parts/bulk": [],
    });
    render(<CourseAdminPage search="?course=k" onGo={() => {}} />);
    await userEvent.click(await screen.findByRole("button", { name: "Thêm nhanh nhiều part vào Bài 2" }));
    const form = screen.getByRole("form", { name: "Thêm nhanh nhiều part" });
    await userEvent.click(within(form).getByLabelText("Mỗi dòng một part"));
    await userEvent.paste("Part 1 Nghe\n\nPart 2: Đọc\nBài tập");
    expect(within(form).getByRole("status")).toHaveTextContent("Sẽ thêm 3 part: Nghe, Đọc, Bài tập");
    await userEvent.click(within(form).getByRole("button", { name: "Thêm 3 part" }));
    expect(sent.find((s) => s.path.endsWith("/lessons/l2/parts/bulk"))?.body).toEqual({ titles: ["Nghe", "Đọc", "Bài tập"] });
  });

  it("saves a part with only a Google Drive PDF and says what each part holds", async () => {
    const child = course("k", "Nghe", "p");
    const withPdf = [{ ...lessons[0], parts: [{ ...lessons[0].parts[0], hasVideo: false, hasPdf: true, blanks: 0 }] }, lessons[1]];
    const sent = backend({
      "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons: withPdf } satisfies CourseDetail,
      "GET /api/v1/course/courses": [],
      "POST /api/v1/course/lessons/l2/parts": { id: "c", lessonId: "l2", position: 1, title: "Tài liệu" },
    });
    render(<CourseAdminPage search="?course=k" onGo={() => {}} />);
    expect(await screen.findByText("PDF")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Thêm part vào Bài 2" }));
    await userEvent.type(screen.getByLabelText("Tên part"), "Tài liệu");
    await userEvent.type(screen.getByLabelText(/Link PDF Google Drive/), "https://drive.google.com/file/d/PPPPPPPPPP/view");
    await userEvent.click(within(screen.getByRole("form", { name: "Part" })).getByRole("button", { name: "Thêm part" }));
    expect(sent.find((s) => s.path.endsWith("/lessons/l2/parts"))?.body).toMatchObject({
      title: "Tài liệu",
      pdfUrl: "https://drive.google.com/file/d/PPPPPPPPPP/view",
      driveUrl: "",
    });
  });

  it("attaches, edits and removes a Google Drive document of a lesson", async () => {
    const child = course("k", "Nghe", "p");
    const doc = { id: "d1", title: "Slide", url: "https://drive.google.com/file/d/AAAAAAAAAA/view", driveUrl: "https://drive.google.com/file/d/AAAAAAAAAA/view" };
    const withDoc = [{ ...lessons[0], documents: [doc] }, lessons[1]];
    const sent = backend({
      "GET /api/v1/course/courses/k": { course: child, parent: { id: "p", title: "IELTS" }, children: [], lessons: withDoc } satisfies CourseDetail,
      "GET /api/v1/course/courses": [],
      "POST /api/v1/course/lessons/l2/documents": { ...doc, id: "d2" },
      "PUT /api/v1/course/documents/d1": doc,
      "DELETE /api/v1/course/documents/d1": null,
    });
    render(<CourseAdminPage search="?course=k" onGo={() => {}} />);
    const link = await screen.findByRole("link", { name: "Slide" });
    expect(link).toHaveAttribute("href", doc.url);
    expect(link).toHaveAttribute("target", "_blank");

    await userEvent.click(screen.getByRole("button", { name: "Đính kèm tài liệu vào Bài 2" }));
    await userEvent.type(screen.getByLabelText("Tên tài liệu"), "Bài tập");
    await userEvent.type(screen.getByLabelText(/Link Google Drive/), "https://drive.google.com/file/d/BBBBBBBBBB/view");
    await userEvent.click(within(screen.getByRole("form", { name: "Tài liệu" })).getByRole("button", { name: "Đính kèm" }));
    expect(sent.find((s) => s.path.endsWith("/lessons/l2/documents"))?.body).toEqual({
      title: "Bài tập",
      driveUrl: "https://drive.google.com/file/d/BBBBBBBBBB/view",
    });

    await userEvent.click(screen.getByRole("button", { name: "Sửa tài liệu Slide" }));
    await userEvent.type(screen.getByLabelText("Tên tài liệu"), " 2");
    await userEvent.click(within(screen.getByRole("form", { name: "Tài liệu" })).getByRole("button", { name: "Lưu" }));
    expect(sent.find((s) => s.method === "PUT" && s.path.endsWith("/documents/d1"))?.body).toMatchObject({ title: "Slide 2" });

    await userEvent.click(screen.getByRole("button", { name: "Xóa tài liệu Slide" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa tài liệu Slide" }));
    expect(sent.some((s) => s.method === "DELETE" && s.path.endsWith("/documents/d1"))).toBe(true);
  });
});

describe("quickTitles", () => {
  it("drops blank lines and, when asked, a leading Lesson number but never the whole title", () => {
    expect(quickTitles("Lesson 10 Mind map 4\n  \nlesson 11: Các mẫu câu\nLesson 12", true)).toEqual(["Mind map 4", "Các mẫu câu", "Lesson 12"]);
    expect(quickTitles("Lesson 2 Danh từ", false)).toEqual(["Lesson 2 Danh từ"]);
    expect(quickTitles("Part 3 Nghe\nlesson 4 X", true, "part")).toEqual(["Nghe", "lesson 4 X"]);
  });
});
