import { useCallback, useEffect, useRef, useState } from "react";

/**
 * Loads a list or object once, again whenever `load` changes, and on demand. A failed reload keeps what is
 * already shown. `load` must be stable (a module function, or wrapped in useCallback).
 */
export function useResource<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T | null>(null);
  const [loadError, setLoadError] = useState(false);
  // A reload asked for through an old render still loads what is wanted now.
  const wanted = useRef(load);
  wanted.current = load;
  const newest = useRef<Promise<void>>(undefined);

  /** Settles once what is shown is at least as new as this request. */
  const reload = useCallback((): Promise<void> => {
    const answer = (async () => wanted.current())();
    // Only the newest answer counts; an overtaken request waits for the one that overtook it.
    const run: Promise<void> = answer.then(
      (next) => {
        if (newest.current !== run) return newest.current;
        setData(next);
        setLoadError(false);
      },
      () => {
        if (newest.current !== run) return newest.current;
        setLoadError(true);
      },
    );
    newest.current = run;
    return run;
  }, []);

  useEffect(() => {
    void reload();
  }, [load, reload]);

  return { data, loadError, reload, loading: data === null && !loadError };
}
