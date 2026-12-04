import type { Kind } from "./api";

/** Short, for a row's badge. */
export const KIND_LABEL: Record<Kind, string> = { expense: "Chi", income: "Thu", saving: "Gửi", withdraw: "Rút" };
/** As a choice, and in a sentence once lowercased. */
export const KIND_NAME: Record<Kind, string> = { expense: "Chi", income: "Thu", saving: "Gửi tiết kiệm", withdraw: "Rút tiết kiệm" };
export const KIND_OPTIONS = (["expense", "income", "saving", "withdraw"] as Kind[]).map((value) => ({ value, label: KIND_NAME[value] }));
/** Colour of a kind: savings move money without earning or spending it. */
export const KIND_TONE: Record<Kind, "income" | "expense" | "saving"> = { expense: "expense", income: "income", saving: "saving", withdraw: "saving" };
export const KIND_SIGN: Record<Kind, string> = { expense: "−", income: "+", saving: "", withdraw: "" };
