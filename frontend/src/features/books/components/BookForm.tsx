import { type FormEvent, useId, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, SelectField, TextField } from "../../../shared/ui";
import { type Book, type BookInput, type BookStatus, STATUS_OPTIONS } from "../api";

export function BookForm({
  label,
  submitLabel,
  initial,
  categories,
  onSubmit,
  onCancel,
}: {
  label: string;
  submitLabel: string;
  initial?: Book;
  /** Categories already in use, offered as suggestions. */
  categories: string[];
  onSubmit: (input: BookInput) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [author, setAuthor] = useState(initial?.author ?? "");
  const [status, setStatus] = useState<BookStatus>(initial?.status ?? "want");
  const [category, setCategory] = useState(initial?.category ?? "");
  const suggestions = useId();
  const form = useSubmit();

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ title, author, status, category, note: initial?.note ?? "" }));
  }

  return (
    <form onSubmit={submit} aria-label={label}>
      <TextField label="Tên sách" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <TextField label="Tác giả (không bắt buộc)" value={author} onValueChange={setAuthor} error={form.errorFor("author")} />
      <TextField
        label="Loại (không bắt buộc)"
        list={suggestions}
        placeholder="Ví dụ: Piano, Technical"
        value={category}
        onValueChange={setCategory}
        error={form.errorFor("category")}
        below={
          <datalist id={suggestions}>
            {categories.map((c) => (
              <option key={c} value={c} />
            ))}
          </datalist>
        }
      />
      <SelectField label="Trạng thái" options={STATUS_OPTIONS} value={status} onValueChange={setStatus} error={form.errorFor("status")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
