import type { Card } from "./api";

/** Right on this many different days and a word counts as remembered. */
export const KNOWN_AFTER = 3;

/** How well a word is remembered, the ones to practise most first. */
export const LEVELS = [
  { key: "forgot", label: "Chưa nhớ" },
  { key: "new", label: "Chưa kiểm tra" },
  { key: "learning", label: "Đang nhớ" },
  { key: "known", label: "Đã nhớ" },
] as const;

export type Level = (typeof LEVELS)[number]["key"];

type Practised = Pick<Card, "streak" | "rightCount" | "wrongCount" | "answeredAt">;

export function levelOf(card: Practised): Level {
  if (!card.answeredAt) return "new";
  if (!card.streak) return "forgot";
  return card.streak < KNOWN_AFTER ? "learning" : "known";
}

const rank = (card: Practised) => LEVELS.findIndex((l) => l.key === levelOf(card));

/**
 * Weakest first: by level, then the more often wrong, then the longer since it was asked. Cards that tie keep
 * the order they came in.
 */
export const byPriority = <T extends Practised>(cards: T[]): T[] =>
  [...cards].sort(
    (a, b) => rank(a) - rank(b) || (b.wrongCount ?? 0) - (a.wrongCount ?? 0) || (a.answeredAt ?? "").localeCompare(b.answeredAt ?? ""),
  );

/** The example with the word blanked out; null when the word cannot be found in it, so it cannot give it away. */
export function blanked(example: string, word: string): string | null {
  const plain = word.replace(/\([^)]*\)/g, "").trim().replace(/^to /i, "");
  if (!plain) return null;
  const escaped = plain.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  // endings such as -s, -ed or -ing go with the word
  const found = new RegExp(`(?<![A-Za-z])${escaped}[A-Za-z]*`, "gi");
  return found.test(example) ? example.replace(found, "_____") : null;
}
