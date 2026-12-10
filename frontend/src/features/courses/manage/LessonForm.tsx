import { type FormEvent, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, TextField } from "../../../shared/ui";
import type { LessonInput, LessonSource } from "../api";
import { previewGapFill } from "../gapFill";

export const EXERCISE_HINT = "Viết đáp án trong [[ ]], nhiều đáp án đúng ngăn bằng |. Ví dụ: I used it to take [[photos|pictures]].";

export function LessonForm({
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  submitLabel: string;
  initial?: LessonSource;
  onSubmit: (input: LessonInput) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [exerciseTitle, setExerciseTitle] = useState(initial?.exerciseTitle ?? "");
  const [exerciseText, setExerciseText] = useState(initial?.exerciseText ?? "");
  const form = useSubmit();
  const preview = previewGapFill(exerciseText);

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ title, exerciseTitle, exerciseText }));
  }

  return (
    <form onSubmit={submit} aria-label="Bài học">
      <TextField label="Tên bài học" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <TextField
        label="Đề bài (không bắt buộc)"
        placeholder="Fill in the blanks with what you hear."
        value={exerciseTitle}
        onValueChange={setExerciseTitle}
        error={form.errorFor("exerciseTitle")}
      />
      <TextField
        label="Bài tập điền chỗ trống (không bắt buộc)"
        rows={8}
        hint={EXERCISE_HINT}
        value={exerciseText}
        onValueChange={setExerciseText}
        error={form.errorFor("exercise") ?? (preview.ok ? undefined : preview.error)}
        below={
          preview.ok && preview.blanks.length > 0 ? (
            <p className="exercise-preview" aria-live="polite">
              {preview.blanks.length} chỗ trống: {preview.blanks.map((b, i) => `${i + 1}. ${b.join(" / ")}`).join("; ")}
            </p>
          ) : null
        }
      />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
