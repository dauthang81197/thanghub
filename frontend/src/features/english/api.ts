import { jsonInit, requestJson } from "../../shared/api";

export type NoteStatus = "processing" | "done" | "failed" | "empty";
export type LessonRef = { id: string; topic: string; status: "pending" | "ready" };
export type Note = { id: string; text: string; status: NoteStatus; createdAt: string; lessons: LessonRef[] };

export type Example = { wrong: string; right: string };
export type Question = { id: string; prompt: string; options: string[]; correctIndex: number; explanation: string };
export type Lesson = {
  id: string;
  noteId: string;
  topic: string;
  status: "pending" | "ready";
  explanation: string | null;
  formula: string | null;
  tips: string | null;
  examples: Example[];
  questions: Question[];
  createdAt: string;
};

export const MAX_NOTE = 3000;

const url = "/api/v1/english";

export const listNotes = () => requestJson<Note[]>(`${url}/notes`);
export const submitNote = (text: string) => requestJson<Note>(`${url}/notes`, jsonInit("POST", { text }));
export const retryNote = (id: string) => requestJson<Note>(`${url}/notes/${id}/retry`, { method: "POST" });
export const getLesson = (id: string) => requestJson<Lesson>(`${url}/lessons/${id}`);
