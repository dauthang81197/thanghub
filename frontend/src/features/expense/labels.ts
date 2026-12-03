import type { Kind } from "./api";

export const KIND_LABEL: Record<Kind, string> = { expense: "Chi", income: "Thu" };
export const KIND_OPTIONS = (["expense", "income"] as Kind[]).map((value) => ({ value, label: KIND_LABEL[value] }));
