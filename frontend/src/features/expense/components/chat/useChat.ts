import { useCallback, useEffect, useState } from "react";
import { type ChatMessage, type Entry, listMessages } from "../../api";

const merge = (a: ChatMessage[], b: ChatMessage[]) =>
  [...new Map([...a, ...b].map((m) => [m.id, m])).values()].sort((x, y) => x.createdAt.localeCompare(y.createdAt));

/** The history as shown: refreshed each time the chat opens, kept up to date with edits made elsewhere. */
export function useChat(open: boolean, edited: Entry | null) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [loaded, setLoaded] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const load = useCallback(async (before?: string) => {
    try {
      const page = await listMessages(before);
      setMessages((now) => merge(now, page.messages));
      // A refresh of the newest page says nothing new about how far back the shown list goes.
      setLoaded((was) => {
        if (before || !was) setHasMore(page.hasMore);
        return true;
      });
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    if (open) void load();
  }, [open, load]);

  const setEntry = useCallback((id: string, entry: Entry | null) => {
    setMessages((now) => now.map((m) => ({ ...m, entries: m.entries.map((r) => (r.id === id ? { id, entry } : r)) })));
  }, []);

  useEffect(() => {
    if (edited) setEntry(edited.id, edited);
  }, [edited, setEntry]);

  const add = useCallback((message: ChatMessage) => setMessages((now) => merge(now, [message])), []);

  return { messages, hasMore, loaded, loadError, load, add, setEntry };
}
