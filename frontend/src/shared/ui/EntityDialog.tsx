import { type FormEvent, useState } from "react";
import { useSubmit } from "../hooks/useSubmit";
import { Dialog } from "./Dialog";
import { FormActions } from "./form/FormActions";
import { FormError } from "./form/FormActions";
import { SelectField } from "./form/SelectField";
import { TextField } from "./form/TextField";

export type FieldSpec = {
  name: string;
  label: string;
  type?: "date" | "password";
  rows?: number;
  /** Makes it a choice; the empty value means none. */
  options?: { value: string; label: string }[];
};

export type Values = Record<string, string>;

/** A dialog that adds or edits one thing from a list of its fields. */
export function EntityDialog({
  title,
  fields,
  initial,
  submitLabel,
  onSubmit,
  onClose,
}: {
  title: string;
  fields: FieldSpec[];
  initial: object;
  submitLabel: string;
  onSubmit: (values: Values) => Promise<void>;
  onClose: () => void;
}) {
  const [values, setValues] = useState<Values>(() =>
    Object.fromEntries(fields.map((f) => [f.name, (initial as Record<string, string | null | undefined>)[f.name] ?? ""])),
  );
  const [shown, setShown] = useState(false);
  const form = useSubmit();
  const set = (name: string) => (value: string) => setValues((all) => ({ ...all, [name]: value }));

  function submit(e: FormEvent) {
    e.preventDefault();
    void form.run(() => onSubmit(values));
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <form aria-label={title} onSubmit={submit} noValidate>
        {fields.map((f, n) =>
          f.options ? (
            <SelectField key={f.name} label={f.label} options={f.options} value={values[f.name]} onValueChange={set(f.name)} error={form.errorFor(f.name)} />
          ) : (
            <TextField
              key={f.name}
              label={f.label}
              type={f.type === "password" && shown ? "text" : f.type}
              rows={f.rows}
              // A login noted here is not the one for this site, so the browser is asked not to fill it in.
              autoComplete={f.type === "password" ? "new-password" : "off"}
              autoFocusInDialog={n === 0}
              value={values[f.name]}
              onValueChange={set(f.name)}
              error={form.errorFor(f.name)}
              below={
                f.type === "password" ? (
                  <button type="button" className="link-btn" aria-pressed={shown} onClick={() => setShown(!shown)}>
                    {shown ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                  </button>
                ) : undefined
              }
            />
          ),
        )}
        <FormError message={form.formError} />
        <FormActions onCancel={onClose} submitLabel={submitLabel} sending={form.sending} />
      </form>
    </Dialog>
  );
}
