import type { ReactNode } from "react";
import { Button } from "../Button";

/** The end of every form: cancel, optional extra actions, then the submit button. */
export function FormActions({ onCancel, submitLabel, sending, children }: { onCancel: () => void; submitLabel: string; sending?: boolean; children?: ReactNode }) {
  return (
    <div className="foot">
      <Button variant="ghost" onClick={onCancel}>
        Hủy
      </Button>
      {children}
      <Button type="submit" variant="primary" disabled={sending}>
        {submitLabel}
      </Button>
    </div>
  );
}

/** An error that belongs to the whole form. */
export function FormError({ message, className }: { message?: string; className?: string }) {
  if (!message) return null;
  return (
    <p role="alert" className={["err", className].filter(Boolean).join(" ")}>
      {message}
    </p>
  );
}
