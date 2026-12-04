import { type FormEvent, useEffect, useRef, useState } from "react";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FormActions, FormError, SelectField, TextField } from "../../../shared/ui";
import type { CalendarEvent, EventInput } from "../api";
import { LEADS, REPEATS, todayInVietnam } from "../labels";

export function EventForm({
  label,
  submitLabel,
  initial,
  date,
  time,
  onSubmit,
  onCancel,
}: {
  label: string;
  submitLabel: string;
  initial?: CalendarEvent;
  /** The day a new event starts out on; today when left out. */
  date?: string;
  /** And its time of day, empty when left out. */
  time?: string;
  onSubmit: (input: EventInput) => Promise<void>;
  onCancel: () => void;
}) {
  // Editing a series edits all of it, so the date shown is its first one, not the row that was pressed.
  const [input, setInput] = useState<EventInput>(() => ({
    title: initial?.title ?? "",
    date: initial?.startDate ?? date ?? todayInVietnam(),
    time: initial?.time ?? time ?? "",
    note: initial?.note ?? "",
    lead: initial ? String(initial.lead) : "10",
    repeat: initial?.repeat ?? "none",
  }));
  const form = useSubmit();
  const element = useRef<HTMLFormElement>(null);
  useEffect(() => {
    element.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
  }, [form.error]);
  const set = (patch: Partial<EventInput>) => setInput((v) => ({ ...v, ...patch }));

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit(input));
  }

  return (
    <form ref={element} onSubmit={submit} aria-label={label} noValidate>
      {initial && initial.repeat !== "none" && <p className="muted">Thay đổi áp dụng cho cả chuỗi lặp.</p>}
      <TextField label="Tên sự kiện" autoFocusInDialog value={input.title} onValueChange={(title) => set({ title })} error={form.errorFor("title")} />
      <TextField label={input.repeat === "none" ? "Ngày" : "Ngày bắt đầu"} type="date" value={input.date} onValueChange={(date) => set({ date })} error={form.errorFor("date")} />
      <TextField label="Giờ" type="time" value={input.time} onValueChange={(time) => set({ time })} error={form.errorFor("time")} />
      <SelectField label="Lặp" options={REPEATS} value={input.repeat} onValueChange={(repeat) => set({ repeat })} error={form.errorFor("repeat")} />
      <SelectField
        label="Nhắc"
        options={LEADS}
        value={input.lead}
        onValueChange={(lead) => set({ lead })}
        error={form.errorFor("lead")}
        hint={input.repeat === "none" ? "Nếu giờ nhắc đã qua thì sự kiện vẫn được lưu nhưng không nhắc." : "Lần nào đã qua giờ nhắc thì bỏ, nhắc từ lần kế."}
      />
      <TextField label="Ghi chú (không bắt buộc)" rows={3} value={input.note} onValueChange={(note) => set({ note })} error={form.errorFor("note")} />
      <FormError message={form.formError} />
      <FormActions onCancel={onCancel} submitLabel={submitLabel} sending={form.sending} />
    </form>
  );
}
