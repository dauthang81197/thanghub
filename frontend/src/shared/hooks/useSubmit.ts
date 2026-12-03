import { useRef, useState } from "react";
import { errorMessage, FieldError, GENERIC_ERROR } from "../api";

/** The state every form needs while saving: one send at a time, and the error placed on its field. */
export function useSubmit(fallback = GENERIC_ERROR) {
  const [error, setError] = useState<{ field?: string; message: string } | null>(null);
  const [sending, setSending] = useState(false);
  const inFlight = useRef(false);

  async function run(action: () => Promise<void>) {
    if (inFlight.current) return;
    inFlight.current = true;
    setSending(true);
    try {
      await action();
      setError(null);
    } catch (e) {
      setError({ field: e instanceof FieldError ? e.field : undefined, message: errorMessage(e, fallback) });
    } finally {
      inFlight.current = false;
      setSending(false);
    }
  }

  return {
    run,
    sending,
    error,
    /** The message for one field, if that field is at fault. */
    errorFor: (field: string) => (error?.field === field ? error.message : undefined),
    /** The message that belongs to no field. */
    formError: error && !error.field ? error.message : undefined,
  };
}
