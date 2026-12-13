import { type FormEvent, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, TextField } from "../../../shared/ui";
import type { PartInput, PartSource } from "../api";
import { previewGapFill } from "../gapFill";

export const EXERCISE_HINT = "Viết đáp án trong [[ ]], nhiều đáp án đúng ngăn bằng |. Ví dụ: I used it to take [[photos|pictures]].";

export function PartForm({
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  submitLabel: string;
  initial?: PartSource;
  onSubmit: (input: PartInput) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [driveUrl, setDriveUrl] = useState(initial?.driveUrl ?? "");
  const [pdfUrl, setPdfUrl] = useState(initial?.pdfUrl ?? "");
  const [exerciseTitle, setExerciseTitle] = useState(initial?.exerciseTitle ?? "");
  const [exerciseText, setExerciseText] = useState(initial?.exerciseText ?? "");
  const form = useSubmit();
  const preview = previewGapFill(exerciseText);

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ title, driveUrl, pdfUrl, exerciseTitle, exerciseText }));
  }

  return (
    <form onSubmit={submit} aria-label="Part">
      <TextField label="Tên part" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <TextField
        label="Link video Google Drive (không bắt buộc)"
        placeholder="https://drive.google.com/file/d/…/view"
        hint="Chia sẻ file ở chế độ “Bất kỳ ai có đường liên kết” rồi dán link vào đây. Có link Drive thì video tải lên không được dùng."
        value={driveUrl}
        onValueChange={setDriveUrl}
        error={form.errorFor("driveUrl")}
      />
      <TextField
        label="Link PDF Google Drive (không bắt buộc)"
        placeholder="https://drive.google.com/file/d/…/view"
        hint="Một part có thể chỉ có PDF, hoặc có cả video và PDF. Chia sẻ file ở chế độ “Bất kỳ ai có đường liên kết”; PDF hiện ngay trong màn học."
        value={pdfUrl}
        onValueChange={setPdfUrl}
        error={form.errorFor("pdfUrl")}
      />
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
