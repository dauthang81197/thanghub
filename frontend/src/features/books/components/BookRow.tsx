import { useState } from "react";
import { errorMessage, isGone } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Badge, Button, ConfirmActions, Dialog, FormError, SelectField } from "../../../shared/ui";
import { type Book, deleteBook, inputOf, STATUS_OPTIONS, updateBook } from "../api";
import { BookForm } from "./BookForm";
import { BookNoteForm } from "./BookNoteForm";

export function BookRow({ book, categories, onChanged }: { book: Book; categories: string[]; onChanged: () => Promise<void> }) {
  const [mode, setMode] = useState<"view" | "edit" | "note">("view");
  const [error, setError] = useState<string>();
  const confirm = useConfirm();

  async function run(action: () => Promise<unknown>, after?: () => void) {
    try {
      await action();
      setError(undefined);
      after?.();
    } catch (e) {
      setError(errorMessage(e));
      // The book may be gone already (404); reload so the list shows the truth.
      if (isGone(e)) after?.();
    }
    await onChanged();
  }

  return (
    <li className="bookrow">
      <div className="book-main">
        <strong className="book-title">{book.title}</strong>
        {book.author && <span className="book-author">{book.author}</span>}
        {book.category && <Badge tone="muted" label={book.category} className="category" />}
        {book.note && mode !== "note" && <p className="book-note">{book.note}</p>}
      </div>
      <SelectField
        className="book-status"
        aria-label={`Trạng thái của ${book.title}`}
        options={STATUS_OPTIONS}
        value={book.status}
        onValueChange={(status) => void run(() => updateBook(book.id, inputOf(book, { status })))}
      />
      <span className="acts">
        <ConfirmActions
          confirm={confirm}
          question="Xóa sách này? Không khôi phục được."
          deleteAriaLabel={`Xóa ${book.title}`}
          confirmLabel="Xóa"
          confirmAriaLabel={`Xác nhận xóa ${book.title}`}
          cancelLabel="Hủy"
          onConfirm={() => void run(() => deleteBook(book.id))}
        >
          <Button variant="ghost" aria-label={`Ghi chú ${book.title}`} onClick={() => setMode(mode === "note" ? "view" : "note")}>
            Ghi chú
          </Button>
          <Button variant="ghost" aria-label={`Sửa ${book.title}`} onClick={() => setMode("edit")}>
            Sửa
          </Button>
        </ConfirmActions>
      </span>
      {mode === "note" && (
        <BookNoteForm book={book} onCancel={() => setMode("view")} onSave={(note) => void run(() => updateBook(book.id, inputOf(book, { note })), () => setMode("view"))} />
      )}
      {mode === "edit" && (
        <Dialog title="Sửa sách" onClose={() => setMode("view")}>
          <BookForm
            label="Sửa sách"
            submitLabel="Lưu thay đổi"
            initial={book}
            categories={categories}
            onCancel={() => setMode("view")}
            onSubmit={async (input) => {
              await updateBook(book.id, { ...input, note: book.note ?? "" });
              setMode("view");
              await onChanged();
            }}
          />
        </Dialog>
      )}
      <FormError message={error && `Sách: ${error}`} className="wide" />
    </li>
  );
}
