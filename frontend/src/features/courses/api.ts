import { jsonInit, requestJson, requestVoid, uploadJson } from "../../shared/api";

/** A subject (môn học): the top of the tree, holding parent courses. */
export type Subject = { id: string; name: string; courseCount: number };

export type Course = {
  id: string;
  /** The subject of a parent course; null for a child, which belongs to its parent's. */
  subjectId: string | null;
  /** The parent course; null for a parent itself (only two levels exist). */
  parentId: string | null;
  title: string;
  level: string | null;
  description: string | null;
  /** A short-lived link to the cover image; null when there is none. */
  coverUrl: string | null;
  /** Child courses of a parent, and lessons of a course (a parent adds up its children's). */
  childCount: number;
  lessonCount: number;
  /** Cups earned under this course, and how many of its exercise parts are done. */
  cups: number;
  doneParts: number;
  gradedParts: number;
  createdAt: string;
};
export type PartRow = {
  id: string;
  position: number;
  title: string;
  hasVideo: boolean;
  hasPdf: boolean;
  blanks: number;
  bestScore: number | null;
  total: number | null;
  attempts: number;
  cups: number;
};
/** A document attached to a lesson; `url` opens the file on Google Drive. */
export type DocumentRow = { id: string; title: string; url: string; driveUrl: string };
export type DocumentInput = { title: string; driveUrl: string };
export type LessonRow = { id: string; position: number; title: string; parts: PartRow[]; documents: DocumentRow[] };
export type Crumb = { id: string; title: string };
/** A parent course has `children`, a child course has `lessons`; `parent` is the way back from a child. */
export type CourseDetail = { course: Course; parent: Crumb | null; children: Course[]; lessons: LessonRow[] };
export type LessonDetail = { lesson: LessonRow; course: Crumb; parent: Crumb };
/** A piece of text, or blank number `blank` (from 1). */
export type Piece = { text: string | null; blank: number | null };
export type Part = {
  id: string;
  lessonId: string;
  courseId: string;
  position: number;
  title: string;
  videoUrl: string | null;
  /** A Google Drive player address; it wins over an uploaded video. */
  driveEmbedUrl: string | null;
  /** A Google Drive PDF shown with the part: the viewer address and the link that opens it on Drive. */
  pdfEmbedUrl: string | null;
  pdfUrl: string | null;
  exerciseTitle: string | null;
  parts: Piece[];
  blanks: number;
};
export type PartSource = {
  id: string;
  lessonId: string;
  position: number;
  title: string;
  videoName: string | null;
  videoSize: number | null;
  driveUrl: string | null;
  pdfUrl: string | null;
  exerciseTitle: string | null;
  exerciseText: string | null;
};
export type Marked = {
  score: number;
  total: number;
  /** Cups this hand-in earned, and the most the part holds now. */
  cups: number;
  bestCups: number;
  /** Whether this hand-in raised the part's cups. */
  improved: boolean;
  results: { blank: number; given: string; correct: boolean; answers: string[] }[];
};
export type CourseInput = { title: string; level: string; description: string; parentId?: string; subjectId?: string };
export type PartInput = { title: string; driveUrl: string; pdfUrl: string; exerciseTitle: string; exerciseText: string };

const url = "/api/v1/course";

export const listSubjects = () => requestJson<Subject[]>(`${url}/subjects`);
export const createSubject = (name: string) => requestJson<Subject>(`${url}/subjects`, jsonInit("POST", { name }));
export const renameSubject = (id: string, name: string) => requestJson<Subject>(`${url}/subjects/${id}`, jsonInit("PUT", { name }));
export const deleteSubject = (id: string) => requestVoid(`${url}/subjects/${id}`, { method: "DELETE" });
export const listCourses = () => requestJson<Course[]>(`${url}/courses`);
export const getCourse = (id: string) => requestJson<CourseDetail>(`${url}/courses/${id}`);
export const createCourse = (input: CourseInput) => requestJson<Course>(`${url}/courses`, jsonInit("POST", input));
export const updateCourse = (id: string, input: CourseInput) => requestJson<Course>(`${url}/courses/${id}`, jsonInit("PUT", input));
export const deleteCourse = (id: string) => requestVoid(`${url}/courses/${id}`, { method: "DELETE" });
export const reorderLessons = (courseId: string, lessonIds: string[]) =>
  requestJson<LessonRow[]>(`${url}/courses/${courseId}/order`, jsonInit("PUT", { lessonIds }));

export const addLesson = (courseId: string, title: string) => requestJson<LessonRow>(`${url}/courses/${courseId}/lessons`, jsonInit("POST", { title }));
/** Several lessons at once, last in the order given; all of them or none. */
export const addLessons = (courseId: string, titles: string[]) =>
  requestJson<LessonRow[]>(`${url}/courses/${courseId}/lessons/bulk`, jsonInit("POST", { titles }));
export const getLesson = (id: string) => requestJson<LessonDetail>(`${url}/lessons/${id}`);
export const renameLesson = (id: string, title: string) => requestJson<LessonRow>(`${url}/lessons/${id}`, jsonInit("PUT", { title }));
export const deleteLesson = (id: string) => requestVoid(`${url}/lessons/${id}`, { method: "DELETE" });
export const addDocument = (lessonId: string, input: DocumentInput) =>
  requestJson<DocumentRow>(`${url}/lessons/${lessonId}/documents`, jsonInit("POST", input));
export const updateDocument = (id: string, input: DocumentInput) => requestJson<DocumentRow>(`${url}/documents/${id}`, jsonInit("PUT", input));
export const deleteDocument = (id: string) => requestVoid(`${url}/documents/${id}`, { method: "DELETE" });
/** Several parts at once, last in the lesson in the order given, each with a title only; all of them or none. */
export const addParts = (lessonId: string, titles: string[]) =>
  requestJson<PartRow[]>(`${url}/lessons/${lessonId}/parts/bulk`, jsonInit("POST", { titles }));
export const reorderParts = (lessonId: string, partIds: string[]) =>
  requestJson<PartRow[]>(`${url}/lessons/${lessonId}/order`, jsonInit("PUT", { partIds }));

export const addPart = (lessonId: string, input: PartInput) => requestJson<PartSource>(`${url}/lessons/${lessonId}/parts`, jsonInit("POST", input));
export const getPart = (id: string) => requestJson<Part>(`${url}/parts/${id}`);
export const getPartSource = (id: string) => requestJson<PartSource>(`${url}/parts/${id}/source`);
export const updatePart = (id: string, input: PartInput) => requestJson<PartSource>(`${url}/parts/${id}`, jsonInit("PUT", input));
export const deletePart = (id: string) => requestVoid(`${url}/parts/${id}`, { method: "DELETE" });
export const submitAnswers = (id: string, answers: string[]) => requestJson<Marked>(`${url}/parts/${id}/attempts`, jsonInit("POST", { answers }));

export const MAX_COVER_BYTES = 5 * 1024 * 1024;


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

export const uploadCover = (id: string, file: File, onProgress?: (fraction: number) => void) =>
  uploadJson<Course>(`${url}/courses/${id}/cover`, "PUT", form(file), onProgress);

/** The Google page where the owner connects Drive once; Google sends the browser back to {@code returnTo}. */
export const connectDrive = (returnTo: string) => requestJson<{ url: string }>(`${url}/drive/connect`, jsonInit("POST", { returnTo }));

export type ExerciseDraft = { exerciseTitle: string; exerciseText: string };

/** The AI writes an exercise from a Drive PDF; nothing is saved, the form shows it for the owner to fix. */
export const generateExercise = (pdfUrl: string) => requestJson<ExerciseDraft>(`${url}/exercise/generate`, jsonInit("POST", { pdfUrl }));
