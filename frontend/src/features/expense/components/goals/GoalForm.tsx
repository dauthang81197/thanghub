import { type FormEvent, useState } from "react";
import { isGone } from "../../../../shared/api";
import { useSubmit } from "../../../../shared/hooks/useSubmit";
import { plainAmount } from "../../../../shared/lib/format";
import { FormActions, FormError, MoneyField, TextField } from "../../../../shared/ui";
import type { Goal, GoalDraft } from "../../api";

export function GoalForm({
  initial,
  onSubmit,
  onCancel,
  onGone,
}: {
  initial?: Goal;
  onSubmit: (draft: GoalDraft) => Promise<void>;
  onCancel: () => void;
  onGone: () => Promise<void>;
}) {
  const [name, setName] = useState(initial?.name ?? "");
  const [target, setTarget] = useState(initial ? plainAmount(initial.target) : "");
  const [deadline, setDeadline] = useState(initial?.deadline ?? "");
  const form = useSubmit("Không lưu được, hãy thử lại.");

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(async () => {
      try {
        await onSubmit({ name, target: target.trim(), deadline });
      } catch (err) {
        if (!isGone(err)) throw err;
        await onGone();
      }
    });
  }

  return (
    <form onSubmit={submit} aria-label={initial ? "Sửa mục tiêu" : "Tạo mục tiêu"}>
      <TextField label="Tên mục tiêu" autoFocusInDialog value={name} onValueChange={setName} error={form.errorFor("name")} />
      <MoneyField label="Số tiền cần đạt" value={target} onValueChange={setTarget} error={form.errorFor("target")} />
      <TextField label="Hạn" type="date" value={deadline} onValueChange={setDeadline} hint="Không bắt buộc." error={form.errorFor("deadline")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={initial ? "Lưu" : "Tạo mục tiêu"} sending={form.sending} />
    </form>
  );
}
