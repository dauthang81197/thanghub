import { type FormEvent, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { Button, FormActions, FormError, TextField } from "../../../shared/ui";
import { errorMessage, FieldError } from "../../../shared/api";
import { connectDrive, generateExercise, type PartInput, type PartSource } from "../api";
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
  const [writing, setWriting] = useState(false);
  const [writeError, setWriteError] = useState<string>();
  const [replace, setReplace] = useState(false);
  const [needsDrive, setNeedsDrive] = useState(false);
  const preview = previewGapFill(exerciseText);

  /** The AI writes the exercise into the fields; an exercise already there is only replaced after a second click. */
  async function write() {
    if (exerciseText.trim() && !replace) {
      setReplace(true);
      return;
    }
    setReplace(false);
    setWriting(true);
    setWriteError(undefined);
    setNeedsDrive(false);
    try {
      const draft = await generateExercise(pdfUrl);
      setExerciseTitle(draft.exerciseTitle);
      setExerciseText(draft.exerciseText);
    } catch (e) {
      setNeedsDrive(e instanceof FieldError && e.field === "drive");
      setWriteError(errorMessage(e, "Không tạo được đề, hãy thử lại."));
    } finally {
      setWriting(false);
    }
  }

  /** The AI reads the PDF through the owner's Drive, connected once; Google sends the browser back to this page. */
  async function connect() {
    try {
      window.location.assign((await connectDrive(window.location.pathname + window.location.search)).url);
    } catch (e) {
      setWriteError(errorMessage(e, "Không kết nối được Google Drive, hãy thử lại."));
    }
  }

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
      <div className="exercise-ai">
        <Button onClick={() => void write()} disabled={!pdfUrl.trim() || writing}>
          {writing ? "Đang tạo đề…" : replace ? "Thay đề hiện tại bằng đề AI?" : "AI tạo đề từ PDF"}
        </Button>
        <span className="muted">Mỗi lần bấm là một lần gọi AI, có tính phí. Đề chỉ điền vào form, bạn xem và sửa rồi mới lưu.</span>
        {writeError && <p role="alert">{writeError}</p>}
        {needsDrive && <Button onClick={() => void connect()}>Kết nối Google Drive</Button>}
      </div>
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
