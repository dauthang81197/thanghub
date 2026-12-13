import { type FormEvent, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { Button, Card, CheckField, ConfirmActions, Dialog, EmptyState, ErrorBanner, FormActions, FormError, TextField } from "../../../shared/ui";
import {
  addLesson,
  addDocument,
  addLessons,
  addParts,
  deleteDocument,
  type DocumentRow,
  updateDocument,
  addPart,
  deleteLesson,
  deletePart,
  getPartSource,
  type LessonRow,
  type PartRow,
  type PartSource,
  renameLesson,
  reorderLessons,
  reorderParts,
  updatePart,
  uploadVideo,
  videoProblem,
} from "../api";
import { lessonNumber, partContents } from "../CoursePage";
import { FileUpload } from "./FileUpload";
import { PartForm } from "./PartForm";

type Dialogs =
  | { kind: "new-lesson" }
  | { kind: "quick-lessons" }
  | { kind: "rename"; lesson: LessonRow }
  | { kind: "new-part"; lessonId: string }
  | { kind: "quick-parts"; lessonId: string }
  | { kind: "new-document"; lessonId: string }
  | { kind: "document"; document: DocumentRow }
  | { kind: "part"; source: PartSource };

/** The lessons of a child course, each with its parts: order, titles, videos and exercises. */
export function ManageLessons({ courseId, lessons, onChanged }: { courseId: string; lessons: LessonRow[]; onChanged: () => void }) {
  const [dialog, setDialog] = useState<Dialogs>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const close = () => setDialog(undefined);

  async function act(action: () => Promise<unknown>, failed: string) {
    setBusy(true);
    setError(undefined);
    try {
      await action();
    } catch (e) {
      setError(errorMessage(e, failed));
    } finally {
      setBusy(false);
    }
  }

  const swap = <T extends { id: string }>(list: T[], from: number, to: number) => {
    const ids = list.map((x) => x.id);
    [ids[from], ids[to]] = [ids[to], ids[from]];
    return ids;
  };
  const moveLesson = (from: number, to: number) =>
    act(async () => {
      await reorderLessons(courseId, swap(lessons, from, to));
      onChanged();
    }, "Không đổi được thứ tự, hãy thử lại.");
  const movePart = (lesson: LessonRow, from: number, to: number) =>
    act(async () => {
      await reorderParts(lesson.id, swap(lesson.parts, from, to));
      onChanged();
    }, "Không đổi được thứ tự, hãy thử lại.");

  return (
    <>
      <div className="manage-lessons-head">
        <h2>Bài học</h2>
        <span className="manage-acts">
          <Button onClick={() => setDialog({ kind: "quick-lessons" })}>Thêm nhanh nhiều bài</Button>
          <Button variant="primary" onClick={() => setDialog({ kind: "new-lesson" })}>
            Thêm bài học
          </Button>
        </span>
      </div>
      {error && <ErrorBanner>{error}</ErrorBanner>}
      {lessons.length === 0 && <EmptyState message="Khóa này chưa có bài học." />}
      {lessons.map((lesson, n) => (
        <LessonCard
          key={lesson.id}
          lesson={lesson}
          busy={busy}
          onUp={n > 0 ? () => void moveLesson(n, n - 1) : undefined}
          onDown={n < lessons.length - 1 ? () => void moveLesson(n, n + 1) : undefined}
          onRename={() => setDialog({ kind: "rename", lesson })}
          onDelete={() =>
            act(async () => {
              await deleteLesson(lesson.id);
              onChanged();
            }, "Không xóa được bài học.")
          }
          onAddPart={() => setDialog({ kind: "new-part", lessonId: lesson.id })}
          onQuickParts={() => setDialog({ kind: "quick-parts", lessonId: lesson.id })}
          onAddDocument={() => setDialog({ kind: "new-document", lessonId: lesson.id })}
          onEditDocument={(document) => setDialog({ kind: "document", document })}
          onDeleteDocument={(id) =>
            act(async () => {
              await deleteDocument(id);
              onChanged();
            }, "Không xóa được tài liệu.")
          }
          onMovePart={(from, to) => void movePart(lesson, from, to)}
          onEditPart={(id) => void act(async () => setDialog({ kind: "part", source: await getPartSource(id) }), "Không mở được part.")}
          onDeletePart={(id) =>
            act(async () => {
              await deletePart(id);
              onChanged();
            }, "Không xóa được part.")
          }
          onChanged={onChanged}
        />
      ))}

      {dialog?.kind === "new-lesson" && (
        <Dialog title="Thêm bài học" onClose={close}>
          <TitleForm
            label="Tên bài học"
            submitLabel="Thêm bài học"
            onCancel={close}
            onSubmit={async (title) => {
              await addLesson(courseId, title);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "quick-lessons" && (
        <Dialog title="Thêm nhanh nhiều bài" onClose={close}>
          <QuickTitlesForm
            noun="lesson"
            onCancel={close}
            onSubmit={async (titles) => {
              await addLessons(courseId, titles);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "quick-parts" && (
        <Dialog title="Thêm nhanh nhiều part" onClose={close}>
          <QuickTitlesForm
            noun="part"
            onCancel={close}
            onSubmit={async (titles) => {
              await addParts(dialog.lessonId, titles);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "rename" && (
        <Dialog title="Đổi tên bài học" onClose={close}>
          <TitleForm
            label="Tên bài học"
            submitLabel="Lưu"
            initial={dialog.lesson.title}
            onCancel={close}
            onSubmit={async (title) => {
              await renameLesson(dialog.lesson.id, title);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "new-document" && (
        <Dialog title="Đính kèm tài liệu" onClose={close}>
          <DocumentForm
            submitLabel="Đính kèm"
            onCancel={close}
            onSubmit={async (input) => {
              await addDocument(dialog.lessonId, input);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "document" && (
        <Dialog title="Sửa tài liệu" onClose={close}>
          <DocumentForm
            submitLabel="Lưu"
            initial={dialog.document}
            onCancel={close}
            onSubmit={async (input) => {
              await updateDocument(dialog.document.id, input);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "new-part" && (
        <Dialog title="Thêm part" onClose={close}>
          <PartForm
            submitLabel="Thêm part"
            onCancel={close}
            onSubmit={async (input) => {
              await addPart(dialog.lessonId, input);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "part" && (
        <Dialog title="Sửa part" onClose={close}>
          <PartForm
            submitLabel="Lưu"
            initial={dialog.source}
            onCancel={close}
            onSubmit={async (input) => {
              await updatePart(dialog.source.id, input);
              close();
              onChanged();
            }}
          />
        </Dialog>
      )}
    </>
  );
}

function LessonCard({
  lesson,
  busy,
  onUp,
  onDown,
  onRename,
  onDelete,
  onAddPart,
  onQuickParts,
  onAddDocument,
  onEditDocument,
  onDeleteDocument,
  onMovePart,
  onEditPart,
  onDeletePart,
  onChanged,
}: {
  lesson: LessonRow;
  busy: boolean;
  onUp?: () => void;
  onDown?: () => void;
  onRename: () => void;
  onDelete: () => Promise<void>;
  onAddPart: () => void;
  onQuickParts: () => void;
  onAddDocument: () => void;
  onEditDocument: (document: DocumentRow) => void;
  onDeleteDocument: (id: string) => Promise<void>;
  onMovePart: (from: number, to: number) => void;
  onEditPart: (id: string) => void;
  onDeletePart: (id: string) => Promise<void>;
  onChanged: () => void;
}) {
  const confirm = useConfirm();
  return (
    <Card className="manage-lesson">
      <div className="manage-row">
        <span className="lesson-no small" aria-hidden="true">
          {lessonNumber(lesson.position)}
        </span>
        <span className="manage-main">
          <strong>{lesson.title}</strong>
          <span className="muted">{lesson.parts.length} part</span>
        </span>
        <span className="manage-acts">
          <Button variant="ghost" aria-label={`Đưa bài ${lesson.title} lên`} disabled={!onUp || busy} onClick={onUp}>
            ↑
          </Button>
          <Button variant="ghost" aria-label={`Đưa bài ${lesson.title} xuống`} disabled={!onDown || busy} onClick={onDown}>
            ↓
          </Button>
          <Button onClick={onRename} aria-label={`Đổi tên bài ${lesson.title}`}>
            Đổi tên
          </Button>
          <ConfirmActions
            confirm={confirm}
            question="Xóa bài này cùng mọi part, video và điểm?"
            deleteAriaLabel={`Xóa bài ${lesson.title}`}
            busy={busy}
            onConfirm={() => void onDelete()}
          />
        </span>
      </div>
      <ol className="manage-list manage-parts">
        {lesson.parts.map((p, n) => (
          <PartRowItem
            key={p.id}
            part={p}
            busy={busy}
            onUp={n > 0 ? () => onMovePart(n, n - 1) : undefined}
            onDown={n < lesson.parts.length - 1 ? () => onMovePart(n, n + 1) : undefined}
            onEdit={() => onEditPart(p.id)}
            onDelete={() => onDeletePart(p.id)}
            onChanged={onChanged}
          />
        ))}
      </ol>
      <span className="manage-acts">
        <Button onClick={onAddPart} aria-label={`Thêm part vào ${lesson.title}`}>
          Thêm part
        </Button>
        <Button onClick={onQuickParts} aria-label={`Thêm nhanh nhiều part vào ${lesson.title}`}>
          Thêm nhanh nhiều part
        </Button>
      </span>
      <h3 className="manage-docs-head">Tài liệu đính kèm</h3>
      <ul className="manage-list manage-docs">
        {lesson.documents.map((d) => (
          <li key={d.id} className="manage-row">
            <span className="manage-main">
              <a href={d.url} target="_blank" rel="noopener noreferrer">
                {d.title}
              </a>
              <span className="muted">Google Drive</span>
            </span>
            <span className="manage-acts">
              <Button onClick={() => onEditDocument(d)} aria-label={`Sửa tài liệu ${d.title}`}>
                Sửa
              </Button>
              <ConfirmActions
                confirm={confirm}
                question="Gỡ tài liệu này khỏi bài? File trên Drive không bị xóa."
                deleteAriaLabel={`Xóa tài liệu ${d.title}`}
                confirmAriaLabel={`Xác nhận xóa tài liệu ${d.title}`}
                busy={busy}
                onConfirm={() => void onDeleteDocument(d.id)}
              />
            </span>
          </li>
        ))}
      </ul>
      <Button onClick={onAddDocument} aria-label={`Đính kèm tài liệu vào ${lesson.title}`}>
        Đính kèm tài liệu (PDF)
      </Button>
    </Card>
  );
}

function PartRowItem({
  part,
  busy,
  onUp,
  onDown,
  onEdit,
  onDelete,
  onChanged,
}: {
  part: PartRow;
  busy: boolean;
  onUp?: () => void;
  onDown?: () => void;
  onEdit: () => void;
  onDelete: () => Promise<void>;
  onChanged: () => void;
}) {
  const confirm = useConfirm();
  return (
    <li className="manage-row">
      <span className="manage-main">
        <strong>
          {part.position}. {part.title}
        </strong>
        <span className="muted">{partContents(part)}</span>
      </span>
      <span className="manage-acts">
        <Button variant="ghost" aria-label={`Đưa ${part.title} lên`} disabled={!onUp || busy} onClick={onUp}>
          ↑
        </Button>
        <Button variant="ghost" aria-label={`Đưa ${part.title} xuống`} disabled={!onDown || busy} onClick={onDown}>
          ↓
        </Button>
        <Button onClick={onEdit} aria-label={`Sửa ${part.title}`}>
          Sửa
        </Button>
        <FileUpload
          label={part.hasVideo ? "Thay video" : "Tải video"}
          accept="video/mp4,video/webm"
          problem={videoProblem}
          upload={(file, progress) => uploadVideo(part.id, file, progress)}
          onDone={onChanged}
        />
        <ConfirmActions
          confirm={confirm}
          question="Xóa part này cùng video và điểm?"
          deleteAriaLabel={`Xóa ${part.title}`}
          busy={busy}
          onConfirm={() => void onDelete()}
        />
      </span>
    </li>
  );
}

/** A title per line; the number shows beside it, so a leading "Lesson 2" or "Part 2" can be left out. */
export function quickTitles(text: string, stripNumber: boolean, noun: "lesson" | "part" = "lesson") {
  const prefix = new RegExp(`^${noun}\\s*\\d+\\s*[:.\\-–]?\\s*`, "i");
  return text
    .split(/\r?\n/)
    .map((line) => {
      const title = line.trim();
      const bare = stripNumber ? title.replace(prefix, "") : title;
      return bare || title;
    })
    .filter(Boolean);
}

const QUICK = {
  lesson: {
    form: "Thêm nhanh nhiều bài",
    label: "Mỗi dòng một bài học",
    placeholder: "Lesson 2 Danh từ\nLesson 3 Mind map 1\nMini Test",
    hint: "Dán cả danh sách; các bài được thêm vào cuối khóa theo đúng thứ tự.",
    strip: 'Bỏ chữ "Lesson N" ở đầu dòng (số bài đã hiện bên cạnh)',
    none: "Chưa có bài nào.",
    unit: "bài",
  },
  part: {
    form: "Thêm nhanh nhiều part",
    label: "Mỗi dòng một part",
    placeholder: "Part 1 Nghe\nPart 2 Đọc\nPart 3 Bài tập",
    hint: "Dán cả danh sách; các part được thêm vào cuối bài theo đúng thứ tự. Video, PDF và bài tập thêm sau bằng nút Sửa.",
    strip: 'Bỏ chữ "Part N" ở đầu dòng (số part đã hiện bên cạnh)',
    none: "Chưa có part nào.",
    unit: "part",
  },
} as const;

function QuickTitlesForm({ noun, onSubmit, onCancel }: { noun: "lesson" | "part"; onSubmit: (titles: string[]) => Promise<void>; onCancel: () => void }) {
  const t = QUICK[noun];
  const [text, setText] = useState("");
  const [strip, setStrip] = useState(true);
  const form = useSubmit();
  const titles = quickTitles(text, strip, noun);
  function submit(ev: FormEvent) {
    ev.preventDefault();
    if (titles.length === 0) return;
    void form.run(() => onSubmit(titles));
  }
  return (
    <form onSubmit={submit} aria-label={t.form}>
      <TextField
        label={t.label}
        autoFocusInDialog
        rows={10}
        value={text}
        onValueChange={setText}
        placeholder={t.placeholder}
        error={form.errorFor("titles")}
        hint={t.hint}
      />
      <CheckField label={t.strip} checked={strip} onCheckedChange={setStrip} />
      <p className="muted" role="status">
        {titles.length === 0 ? t.none : `Sẽ thêm ${titles.length} ${t.unit}: ${titles.slice(0, 3).join(", ")}${titles.length > 3 ? "…" : ""}`}
      </p>
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={titles.length > 1 ? `Thêm ${titles.length} ${t.unit}` : `Thêm ${t.unit}`} sending={form.sending} />
    </form>
  );
}

function DocumentForm({
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  submitLabel: string;
  initial?: DocumentRow;
  onSubmit: (input: { title: string; driveUrl: string }) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial?.title ?? "");
  const [driveUrl, setDriveUrl] = useState(initial?.driveUrl ?? "");
  const form = useSubmit();
  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ title, driveUrl }));
  }
  return (
    <form onSubmit={submit} aria-label="Tài liệu">
      <TextField label="Tên tài liệu" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <TextField
        label="Link Google Drive của file PDF"
        placeholder="https://drive.google.com/file/d/…/view"
        hint="Chia sẻ file ở chế độ “Bất kỳ ai có đường liên kết” rồi dán link vào đây. Người học bấm tên tài liệu để mở trên Drive."
        value={driveUrl}
        onValueChange={setDriveUrl}
        error={form.errorFor("driveUrl")}
      />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}

function TitleForm({
  label,
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  label: string;
  submitLabel: string;
  initial?: string;
  onSubmit: (title: string) => Promise<void>;
  onCancel: () => void;
}) {
  const [title, setTitle] = useState(initial ?? "");
  const form = useSubmit();
  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit(title));
  }
  return (
    <form onSubmit={submit} aria-label="Bài học">
      <TextField label={label} autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
