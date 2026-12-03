import { useState } from "react";

/**
 * A destructive action asked twice. The two sets of buttons are keyed apart so React never reuses the
 * pressed button as the confirm one; focus goes to cancel, and back to the opener after cancelling.
 */
export function useConfirm() {
  const [state, setState] = useState<"idle" | "asking" | "cancelled">("idle");
  return {
    asking: state === "asking",
    cancelled: state === "cancelled",
    ask: () => setState("asking"),
    cancel: () => setState("cancelled"),
  };
}

export type Confirm = ReturnType<typeof useConfirm>;
