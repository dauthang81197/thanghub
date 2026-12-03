import { useCallback, useEffect, useState } from "react";

/**
 * Loads a list or object once and on demand. A failed reload keeps what is already shown.
 * `load` must be stable (a module function, or wrapped in useCallback).
 */
export function useResource<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T | null>(null);
  const [loadError, setLoadError] = useState(false);

  const reload = useCallback(async () => {
    try {
      setData(await load());
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, [load]);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { data, loadError, reload, loading: data === null && !loadError };
}
