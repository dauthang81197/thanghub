import { type FormEvent, useId, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, TextField } from "../../../shared/ui";
import type { Course, CourseInput } from "../api";

export function CourseForm({
  submitLabel,
  initial,
  levels,
  parentId,
  onSubmit,
  onCancel,
}: {
  submitLabel: string;
  initial?: Course;
  /** Levels already in use, offered as suggestions. */
  levels: string[];
  /** Making a child of this parent: no level (the parent's groups the catalog). */
  parentId?: string;
  onSubmit: (input: CourseInput) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [level, setLevel] = useState(initial?.level ?? "");
  const [description, setDescription] = useState(initial?.description ?? "");
  const suggestions = useId();
  const form = useSubmit();

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ title, level: parentId ? "" : level, description, parentId }));
  }

  return (
    <form onSubmit={submit} aria-label="Khóa học">
      <TextField label="Tên khóa học" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      {!parentId && (
      <TextField
        label="Trình độ (không bắt buộc)"
        list={suggestions}
        placeholder="Ví dụ: IELTS Nền tảng"
        value={level}
        onValueChange={setLevel}
        error={form.errorFor("level")}
        below={
          <datalist id={suggestions}>
            {levels.map((l) => (
              <option key={l} value={l} />
            ))}
          </datalist>
        }
      />
      )}
      <TextField label="Mô tả (không bắt buộc)" rows={3} value={description} onValueChange={setDescription} error={form.errorFor("description")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
