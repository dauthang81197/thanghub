import { type FormEvent, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { Button, Card, ConfirmActions, Dialog, ErrorBanner, FormActions, FormError, TextField } from "../../../shared/ui";
import { createSubject, deleteSubject, renameSubject, type Subject } from "../api";

/** The subjects: add one, rename it, or remove it once it holds no course. */
export function ManageSubjects({ subjects, onChanged }: { subjects: Subject[]; onChanged: () => void }) {
  const [dialog, setDialog] = useState<{ subject?: Subject }>();
  const [error, setError] = useState<string>();

  return (
    <Card className="manage-subjects">
      <h2>Môn học</h2>
      {error && <ErrorBanner>{error}</ErrorBanner>}
      <ul className="manage-list">
        {subjects.map((s) => (
          <SubjectRow key={s.id} subject={s} onRename={() => setDialog({ subject: s })} onChanged={onChanged} onError={setError} />
        ))}
      </ul>
      <Button onClick={() => setDialog({})}>Thêm môn học</Button>
      {dialog && (
        <Dialog title={dialog.subject ? "Đổi tên môn học" : "Thêm môn học"} onClose={() => setDialog(undefined)}>
          <SubjectForm
            initial={dialog.subject?.name}
            submitLabel={dialog.subject ? "Lưu" : "Thêm môn học"}
            onCancel={() => setDialog(undefined)}
            onSubmit={async (name) => {
              if (dialog.subject) await renameSubject(dialog.subject.id, name);
              else await createSubject(name);
              setDialog(undefined);
              onChanged();
            }}
          />
        </Dialog>
      )}
    </Card>
  );
}

function SubjectRow({
  subject: s,
  onRename,
  onChanged,
  onError,
}: {
  subject: Subject;
  onRename: () => void;
  onChanged: () => void;
  onError: (message: string | undefined) => void;
}) {
  const confirm = useConfirm();
  const [busy, setBusy] = useState(false);

  async function remove() {
    setBusy(true);
    onError(undefined);
    try {
      await deleteSubject(s.id);
      onChanged();
    } catch (e) {
      onError(errorMessage(e, "Không xóa được môn học."));
      confirm.cancel();
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="manage-row">
      <span className="manage-main">
        <strong>{s.name}</strong>
        <span className="muted">{s.courseCount} khóa học</span>
      </span>
      <span className="manage-acts">
        <Button onClick={onRename} aria-label={`Đổi tên môn ${s.name}`}>
          Đổi tên
        </Button>
        <ConfirmActions
          confirm={confirm}
          question={s.courseCount > 0 ? "Môn còn khóa học nên chưa xóa được. Vẫn thử xóa?" : "Xóa môn học này?"}
          deleteAriaLabel={`Xóa môn ${s.name}`}
          confirmAriaLabel={`Xác nhận xóa môn ${s.name}`}
          busy={busy}
          onConfirm={() => void remove()}
        />
      </span>
    </li>
  );
}

function SubjectForm({
  initial,
  submitLabel,
  onSubmit,
  onCancel,
}: {
  initial?: string;
  submitLabel: string;
  onSubmit: (name: string) => Promise<void>;
  onCancel: () => void;
}) {
  const [name, setName] = useState(initial ?? "");
  const form = useSubmit();
  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit(name));
  }
  return (
    <form onSubmit={submit} aria-label="Môn học">
      <TextField label="Tên môn học" placeholder="Ví dụ: Tiếng Anh TOEIC" autoFocusInDialog value={name} onValueChange={setName} error={form.errorFor("name")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
