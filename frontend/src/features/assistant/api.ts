import { apiFetch, jsonInit, requestJson } from "../../shared/api";

/** One field of a proposed change: only `after` for something new, only `before` for something being removed. */
export type Line = { label: string; before: string | null; after: string | null };
export type Change = { title: string; lines: Line[] };
export type Status = "none" | "pending" | "done" | "cancelled" | "failed";
export type ChatMessage = {
  id: string;
  text: string | null;
  hasImage: boolean;
  reply: string;
  changes: Change[];
  status: Status;
  statusNote: string | null;
  createdAt: string;
};
export type ChatHistory = { messages: ChatMessage[]; hasMore: boolean };
export type Picture = { type: string; data: string };
export type Outgoing = { id: string; text: string; picture: Picture | null };

const url = "/api/v1/assistant/messages";

/** The newest messages, oldest first; with `before`, the ones older than that message. */
export const listMessages = (before?: string) => requestJson<ChatHistory>(before ? `${url}?before=${before}` : url);

export const sendMessage = ({ id, text, picture }: Outgoing) =>
  requestJson<ChatMessage>(url, jsonInit("POST", { id, text, imageType: picture?.type, imageData: picture?.data }));

export const confirmChanges = (id: string) => requestJson<ChatMessage>(`${url}/${id}/confirm`, { method: "POST" });

export const cancelChanges = (id: string) => requestJson<ChatMessage>(`${url}/${id}/cancel`, { method: "POST" });

/** The picture needs the access token, so an `<img src>` alone cannot load it. */
export async function messageImage(id: string): Promise<Blob> {
  const res = await apiFetch(`${url}/${id}/image`);
  if (!res.ok) throw new Error(`image failed: ${res.status}`);
  return res.blob();
}
