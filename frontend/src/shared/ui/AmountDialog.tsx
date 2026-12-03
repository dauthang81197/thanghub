import { type FormEvent, useState } from "react";
import { useSubmit } from "../hooks/useSubmit";
import { Dialog } from "./Dialog";
import { FormActions } from "./form/FormActions";
import { MoneyField } from "./form/MoneyField";

/** A dialog with one money field. A wrong amount keeps the dialog open and shows the server's message. */
export function AmountDialog({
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
  const form = useSubmit("Không lưu được, hãy thử lại.");

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(async () => {
      await onSubmit(value.trim());
      onClose();
    });
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <form onSubmit={submit} aria-label={title}>
        {hint && <p className="hint">{hint}</p>}
        <MoneyField label={label} autoFocusInDialog value={value} onValueChange={setValue} error={form.error?.message} />
        <FormActions onCancel={onClose} submitLabel={submitLabel} sending={form.sending} />
      </form>
    </Dialog>
  );
}
