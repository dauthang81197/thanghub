import { useState } from "react";
import { FormActions, TextField } from "../../../shared/ui";
import type { Book } from "../api";

export function BookNoteForm({ book, onSave, onCancel }: { book: Book; onSave: (note: string) => void; onCancel: () => void }) {
  const [note, setNote] = useState(book.note ?? "");
  return (
    <form
      className="wide"
      aria-label={`Ghi chú cho ${book.title}`}
      onSubmit={(ev) => {
        ev.preventDefault();
        onSave(note);
      }}
    >
      <TextField aria-label={`Nội dung ghi chú của ${book.title}`} rows={4} autoFocus value={note} onValueChange={setNote} />
      <FormActions onCancel={onCancel} submitLabel="Lưu ghi chú" />
    </form>
  );
}
