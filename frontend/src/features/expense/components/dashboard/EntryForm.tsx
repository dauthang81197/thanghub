import { type FormEvent, useEffect, useState } from "react";
import { useSubmit } from "../../../../shared/hooks/useSubmit";
import { Button, FormActions, FormError, MoneyField, SegmentedControl, SelectField, TextField, useDialogSaved } from "../../../../shared/ui";
import type { Category, Entry, Kind, NewEntry } from "../../api";
import { KIND_OPTIONS } from "../../labels";

export function EntryForm({
  categories,
  initial,
  onSubmit,
  onCancel,
  onNeedCategory,
  onKind,
}: {
  categories: Category[];
  initial?: Entry;
  onSubmit: (entry: NewEntry, again: boolean) => Promise<void>;
  onCancel: () => void;
  onNeedCategory: () => void;
  /** Told which kind is chosen: an income form shows the salary. */
  onKind?: (kind: Kind) => void;
}) {
  const label = initial ? "Sửa khoản" : "Ghi khoản";
  const [kind, setKind] = useState<Kind>(initial?.kind ?? "expense");
  const [amount, setAmount] = useState(initial?.amount ?? "");
  const [date, setDate] = useState(initial?.date ?? "");
  const [categoryId, setCategoryId] = useState(initial?.categoryId ?? "");
  const [note, setNote] = useState(initial?.note ?? "");
  useEffect(() => onKind?.(kind), [kind, onKind]);
  const form = useSubmit();
  const markSaved = useDialogSaved();
  // An archived category cannot be picked for new entries, but an entry already in one may keep it.
  const choices = categories.filter((c) => !c.archived || c.id === initial?.categoryId);

  function send(keepOpen: boolean) {
    void form.run(async () => {
      await onSubmit({ kind, amount, date, categoryId, note }, keepOpen);
      if (keepOpen) {
        setAmount("");
        setNote("");
        markSaved();
      }
    });
  }

  function submit(ev: FormEvent) {
    ev.preventDefault();
    send(false);
  }

  return (
    <form onSubmit={submit} aria-label={label}>
      <SegmentedControl label="Loại" options={KIND_OPTIONS} value={kind} onValueChange={setKind} error={form.errorFor("kind")} />
      <MoneyField label="Số tiền" autoFocusInDialog value={amount} onValueChange={setAmount} error={form.errorFor("amount")} />
      <SelectField
        label="Danh mục"
        options={[{ value: "", label: "Chọn danh mục" }, ...choices.map((c) => ({ value: c.id, label: c.name }))]}
        value={categoryId}
        onValueChange={setCategoryId}
        error={form.errorFor("categoryId")}
        below={
          choices.length === 0 && (
            <p className="hint">
              Chưa có danh mục.{" "}
              <Button variant="ghost" onClick={onNeedCategory}>
                Tạo danh mục đầu tiên
              </Button>
            </p>
          )
        }
      />
      <TextField label="Ngày" type="date" value={date} onValueChange={setDate} hint="Để trống là hôm nay." error={form.errorFor("date")} />
      <TextField label="Ghi chú" value={note} onValueChange={setNote} error={form.errorFor("note")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={initial ? "Lưu" : label} sending={form.sending}>
        {!initial && (
          <Button disabled={form.sending} onClick={() => send(true)}>
            Lưu và thêm tiếp
          </Button>
        )}
      </FormActions>
    </form>
  );
}
