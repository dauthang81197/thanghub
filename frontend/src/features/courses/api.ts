import { jsonInit, requestJson, requestVoid, uploadJson } from "../../shared/api";

export type Course = {
  id: string;
  title: string;
  level: string | null;
  description: string | null;
  /** A short-lived link to the cover image; null when there is none. */
  coverUrl: string | null;
  lessonCount: number;
  /** Cups earned across the course's exercises, and how many of them are done. */
  cups: number;
  doneLessons: number;
  gradedLessons: number;
  createdAt: string;
};
export type LessonRow = {
  id: string;
  position: number;
  title: string;
  hasVideo: boolean;
  blanks: number;
  bestScore: number | null;
  total: number | null;
  attempts: number;
  cups: number;
};
export type CourseDetail = { course: Course; lessons: LessonRow[] };
/** A piece of text, or blank number `blank` (from 1). */
export type Part = { text: string | null; blank: number | null };
export type Lesson = {
  id: string;
  courseId: string;
  position: number;
  title: string;
  videoUrl: string | null;
  exerciseTitle: string | null;
  parts: Part[];
  blanks: number;
};
export type LessonSource = {
  id: string;
  courseId: string;
  position: number;
  title: string;
  videoName: string | null;
  videoSize: number | null;
  exerciseTitle: string | null;
  exerciseText: string | null;
};
export type Marked = {
  score: number;
  total: number;
  /** Cups this hand-in earned, and the most the lesson holds now. */
  cups: number;
  bestCups: number;
  /** Whether this hand-in raised the lesson's cups. */
  improved: boolean;
  results: { blank: number; given: string; correct: boolean; answers: string[] }[];
};
export type CourseInput = { title: string; level: string; description: string };
export type LessonInput = { title: string; exerciseTitle: string; exerciseText: string };

const url = "/api/v1/course";

export const listCourses = () => requestJson<Course[]>(`${url}/courses`);
export const getCourse = (id: string) => requestJson<CourseDetail>(`${url}/courses/${id}`);
export const createCourse = (input: CourseInput) => requestJson<Course>(`${url}/courses`, jsonInit("POST", input));
export const updateCourse = (id: string, input: CourseInput) => requestJson<Course>(`${url}/courses/${id}`, jsonInit("PUT", input));
export const deleteCourse = (id: string) => requestVoid(`${url}/courses/${id}`, { method: "DELETE" });
export const reorderLessons = (id: string, lessonIds: string[]) =>
  requestJson<LessonRow[]>(`${url}/courses/${id}/order`, jsonInit("PUT", { lessonIds }));

export const getLesson = (id: string) => requestJson<Lesson>(`${url}/lessons/${id}`);
export const getLessonSource = (id: string) => requestJson<LessonSource>(`${url}/lessons/${id}/source`);
export const addLesson = (courseId: string, input: LessonInput) =>
  requestJson<LessonSource>(`${url}/courses/${courseId}/lessons`, jsonInit("POST", input));
export const updateLesson = (id: string, input: LessonInput) => requestJson<LessonSource>(`${url}/lessons/${id}`, jsonInit("PUT", input));
export const deleteLesson = (id: string) => requestVoid(`${url}/lessons/${id}`, { method: "DELETE" });
export const submitAnswers = (id: string, answers: string[]) => requestJson<Marked>(`${url}/lessons/${id}/attempts`, jsonInit("POST", { answers }));

export const MAX_VIDEO_BYTES = 500 * 1024 * 1024;
export const MAX_COVER_BYTES = 5 * 1024 * 1024;

/** Why this file cannot be sent, if it cannot. The server checks the bytes again. */
export function videoProblem(file: File) {
  if (!/\.(mp4|m4v|webm)$/i.test(file.name) && !/^video\/(mp4|webm)$/.test(file.type)) return "Video phải là file mp4 hoặc webm.";
  if (file.size > MAX_VIDEO_BYTES) return "Video tối đa 500 MB.";
  return undefined;
}

export function coverProblem(file: File) {
  if (!/^image\/(jpeg|png|webp)$/.test(file.type) && !/\.(jpe?g|png|webp)$/i.test(file.name)) return "Ảnh bìa phải là jpg, png hoặc webp.";
  if (file.size > MAX_COVER_BYTES) return "Ảnh bìa tối đa 5 MB.";
  return undefined;
}

const form = (file: File) => {
  const body = new FormData();
  body.append("file", file);
  return body;
};

export const uploadVideo = (id: string, file: File, onProgress?: (fraction: number) => void) =>
  uploadJson<LessonSource>(`${url}/lessons/${id}/video`, "PUT", form(file), onProgress);
export const uploadCover = (id: string, file: File, onProgress?: (fraction: number) => void) =>
  uploadJson<Course>(`${url}/courses/${id}/cover`, "PUT", form(file), onProgress);
