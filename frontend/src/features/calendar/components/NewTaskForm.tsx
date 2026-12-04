import { type FormEvent, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, TextField } from "../../../shared/ui";
import { dayLabel } from "../labels";

/** Only the name: the day and time are the ones picked, and the rest is filled in on the Task page. */
export function NewTaskForm({ date, time, onSubmit, onCancel }: { date: string; time?: string; onSubmit: (title: string) => Promise<void>; onCancel: () => void }) {
  const [title, setTitle] = useState("");
  const form = useSubmit("Không tạo được task, hãy thử lại.");

  function submit(e: FormEvent) {
    e.preventDefault();
    void form.run(() => onSubmit(title));
  }

  return (
    <form onSubmit={submit} aria-label="Thêm task" noValidate>
      <p className="muted">
        Hạn: {dayLabel(date)}
        {time && `, ${time}`}
      </p>
      <TextField label="Task name" autoFocusInDialog value={title} onValueChange={setTitle} error={form.errorFor("title")} />
      <FormError message={form.error && form.error.field !== "title" ? form.error.message : undefined} />
      <FormActions onCancel={onCancel} submitLabel="Lưu task" sending={form.sending} />
    </form>
  );
}
