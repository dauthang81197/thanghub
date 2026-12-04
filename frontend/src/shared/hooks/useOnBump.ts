import { useEffect, useRef } from "react";

/**
 * Runs `then` each time `version` changes, not on the first render. A page uses it to load its data again after
 * something outside it (the assistant) changed that data, while keeping what it was showing.
 */
export function useOnBump(version: number, then: () => void) {
  const seen = useRef(version);
  const latest = useRef(then);
  latest.current = then;
  useEffect(() => {
    if (seen.current === version) return;
    seen.current = version;
    latest.current();
  }, [version]);
}
