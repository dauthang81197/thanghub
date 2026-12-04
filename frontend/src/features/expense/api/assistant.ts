import { apiFetch, jsonInit, requestJson } from "../../../shared/api";
import type { Entry } from "./entries";

/** `entry` is the entry as it is now, or null once it has been deleted. */
export type Recorded = { id: string; entry: Entry | null };
export type ChatMessage = {
  id: string;
  text: string | null;
  hasImage: boolean;
  reply: string;
  entries: Recorded[];
  createdAt: string;
};
export type ChatHistory = { messages: ChatMessage[]; hasMore: boolean };
export type Picture = { type: string; data: string };
export type Outgoing = { id: string; text: string; picture: Picture | null };

const url = "/api/v1/expense/assistant/messages";

/** The newest messages, oldest first; with `before`, the ones older than that message. */
export const listMessages = (before?: string) => requestJson<ChatHistory>(before ? `${url}?before=${before}` : url);

export const sendMessage = ({ id, text, picture }: Outgoing) =>
  requestJson<ChatMessage>(url, jsonInit("POST", { id, text, imageType: picture?.type, imageData: picture?.data }));

/** The picture needs the access token, so an `<img src>` alone cannot load it. */
export async function messageImage(id: string): Promise<Blob> {
  const res = await apiFetch(`${url}/${id}/image`);
  if (!res.ok) throw new Error(`image failed: ${res.status}`);
  return res.blob();
}
