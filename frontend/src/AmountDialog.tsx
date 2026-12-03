import { type FormEvent, useState } from "react";
import AmountPreview from "./AmountPreview";
import Dialog from "./Dialog";
import { FieldError } from "./expenseApi";

/** A dialog with one money field. A wrong amount keeps the dialog open and shows the server's message. */
export default function AmountDialog({
  title,
  label,
  initial = "",
  hint,
  submitLabel,
  onSubmit,
  onClose,
}: {
  title: string;
  label: string;
  initial?: string;
  hint?: string;
  submitLabel: string;
  onSubmit: (amount: string) => Promise<void>;
  onClose: () => void;
}) {
  const [value, setValue] = useState(initial);
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    setSending(true);
    setError(null);
    try {
      await onSubmit(value.trim());
      onClose();
    } catch (err) {
      setError(err instanceof FieldError ? err.message : "Không lưu được, hãy thử lại.");
    } finally {
      setSending(false);
    }
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <form onSubmit={submit} aria-label={title}>
        {hint && <p className="hint">{hint}</p>}
        <div className="field">
          <label htmlFor="amount-dialog">{label}</label>
          <input
            id="amount-dialog"
            className="input money"
            inputMode="decimal"
            autoComplete="off"
            data-autofocus
            value={value}
            aria-invalid={error ? true : undefined}
            onChange={(e) => setValue(e.target.value)}
          />
          <AmountPreview value={value} />
          {error && (
            <p role="alert" className="err">
              {error}
            </p>
          )}
        </div>
        <div className="foot">
          <button type="button" className="btn ghost" onClick={onClose}>
            Hủy
          </button>
          <button type="submit" className="btn primary" disabled={sending}>
            {submitLabel}
          </button>
        </div>
      </form>
    </Dialog>
  );
}
