import { useRef, useState } from "react";
import { savePage } from "./api";

/**
 * Keeps the page being read on the server. One request at a time, always ending on the latest page,
 * so fast page turning neither floods the server nor saves an older page last.
 */
export function usePageSaver(bookId: string) {
  const wanted = useRef(0);
  const running = useRef<Promise<void> | null>(null);
  const [failed, setFailed] = useState(false);

  async function drain() {
    let sent = 0;
    while (sent !== wanted.current) {
      sent = wanted.current;
      try {
        await savePage(bookId, sent);
        setFailed(false);
      } catch {
        // Reading goes on; the next page turn tries again.
        setFailed(true);
      }
    }
    running.current = null;
  }

  return {
    failed,
    save(page: number) {
      wanted.current = page;
      running.current ??= drain();
    },
    /** Resolves once nothing is left to send. */
    settled: () => running.current ?? Promise.resolve(),
  };
}
