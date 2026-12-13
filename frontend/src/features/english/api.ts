import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type NoteStatus = "processing" | "done" | "failed" | "empty";
export type LessonRef = {
  id: string;
  topic: string;
  status: "pending" | "ready";
  /** When the review session of this lesson starts; null until it has one. */
  sessionAt: string | null;
  /** The task and the calendar event both exist. */
  scheduled: boolean;
  passed: boolean;
  bestScore: number | null;
};
export type Note = { id: string; text: string; status: NoteStatus; createdAt: string; lessons: LessonRef[] };

export type Example = { wrong: string; right: string };
export type Question = { id: string; prompt: string; options: string[] };
export type Marked = {
  score: number;
  total: number;
  passed: boolean;
  /** The review task was moved to a finished status. */
  taskDone: boolean;
  results: { questionId: string; chosen: number; correctIndex: number; explanation: string }[];
};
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
  passed: boolean;
  bestScore: number | null;
  attempts: number;
  regenerating: boolean;
  version: number;
  createdAt: string;
};

export const MAX_NOTE = 3000;

const url = "/api/v1/english";

export const listNotes = () => requestJson<Note[]>(`${url}/notes`);
export const submitNote = (text: string) => requestJson<Note>(`${url}/notes`, jsonInit("POST", { text }));
export const retryNote = (id: string) => requestJson<Note>(`${url}/notes/${id}/retry`, { method: "POST" });
export const getLesson = (id: string) => requestJson<Lesson>(`${url}/lessons/${id}`);
export const rescheduleNotes = () => requestJson<Note[]>(`${url}/schedule`, { method: "POST" });
export const submitAttempt = (id: string, answers: number[], version?: number) =>
  requestJson<Marked>(`${url}/lessons/${id}/attempts`, jsonInit("POST", { answers, version }));

export type VocabNote = { id: string; text: string; status: NoteStatus; createdAt: string };
export type Card = {
  id: string;
  word: string;
  ipa: string;
  meaning: string;
  example: string;
  createdAt: string;
  /** Days in a row the word was typed right. */
  streak: number;
  rightCount: number;
  wrongCount: number;
  answeredAt: string | null;
};
export type CardDraft = { word: string; ipa: string; meaning: string; example: string };

const vocab = `${url}/vocab`;

export const listVocabNotes = () => requestJson<VocabNote[]>(`${vocab}/notes`);
export const submitVocab = (text: string) => requestJson<VocabNote>(`${vocab}/notes`, jsonInit("POST", { text }));
export const retryVocab = (id: string) => requestJson<VocabNote>(`${vocab}/notes/${id}/retry`, { method: "POST" });
export const listCards = (q: string) => requestJson<Card[]>(`${vocab}/cards?q=${encodeURIComponent(q)}`);
export const updateCard = (id: string, draft: CardDraft) => requestJson<Card>(`${vocab}/cards/${id}`, jsonInit("PATCH", draft));
export const answerCard = (id: string, answer: string) =>
  requestJson<{ correct: boolean; card: Card }>(`${vocab}/cards/${id}/answer`, jsonInit("POST", { answer }));
export const deleteCard = (id: string) => requestVoid(`${vocab}/cards/${id}`, { method: "DELETE" });
export const regenerateLesson = (id: string) => requestJson<Lesson>(`${url}/lessons/${id}/regenerate`, { method: "POST" });
