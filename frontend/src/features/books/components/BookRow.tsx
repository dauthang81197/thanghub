import { useState } from "react";
import { errorMessage, isGone } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Badge, Button, ConfirmActions, Dialog, FormError, SelectField } from "../../../shared/ui";
import { attachPdf, type Book, deleteBook, inputOf, pdfProblem, STATUS_OPTIONS, updateBook } from "../api";
import { BookForm } from "./BookForm";
import { BookNoteForm } from "./BookNoteForm";
import { PdfButton } from "./PdfButton";

export function BookRow({
  book,
  categories,
  onChanged,
  onRead,
}: {
  book: Book;
  categories: string[];
  onChanged: () => Promise<void>;
  onRead: () => void;
}) {
  const [mode, setMode] = useState<"view" | "edit" | "note">("view");
  const [error, setError] = useState<string>();
  const confirm = useConfirm();
  const [uploading, setUploading] = useState(false);
  /** A file chosen to replace the current one, waiting for a yes. */
  const [replacement, setReplacement] = useState<File>();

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

  async function send(file: File) {
    setReplacement(undefined);
    setUploading(true);
    await run(() => attachPdf(book.id, file));
    setUploading(false);
  }

  function choose(file: File) {
    const problem = pdfProblem(file);
    setError(problem);
    if (problem) return;
    if (book.fileName) setReplacement(file);
    else void send(file);
  }

  return (
    <li className="bookrow">
      <div className="book-main">
        <strong className="book-title">{book.title}</strong>
        {book.author && <span className="book-author">{book.author}</span>}
        {book.category && <Badge tone="muted" label={book.category} className="category" />}
        {book.fileName && (
          <span className="book-file">
            PDF · {book.fileName}
            {book.lastPage && ` · đang ở trang ${book.lastPage}`}
          </span>
        )}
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
          question={book.fileName ? "Xóa sách này và file PDF? Không khôi phục được." : "Xóa sách này? Không khôi phục được."}
          deleteAriaLabel={`Xóa ${book.title}`}
          confirmLabel="Xóa"
          confirmAriaLabel={`Xác nhận xóa ${book.title}`}
          cancelLabel="Hủy"
          onConfirm={() => void run(() => deleteBook(book.id))}
        >
          {book.fileName && (
            <Button variant="secondary" size="small" aria-label={`Đọc ${book.title}`} onClick={onRead}>
              Đọc
            </Button>
          )}
          <PdfButton
            variant="ghost"
            label={book.fileName ? "Thay PDF" : "Gắn PDF"}
            aria-label={`${book.fileName ? "Thay" : "Gắn"} PDF cho ${book.title}`}
            busy={uploading}
            onFile={choose}
          />
          <Button variant="ghost" aria-label={`Ghi chú ${book.title}`} onClick={() => setMode(mode === "note" ? "view" : "note")}>
            Ghi chú
          </Button>
          <Button variant="ghost" aria-label={`Sửa ${book.title}`} onClick={() => setMode("edit")}>
            Sửa
          </Button>
        </ConfirmActions>
      </span>
      {replacement && (
        <div className="wide book-replace" role="group" aria-label={`Thay PDF của ${book.title}`}>
          <span>Thay file PDF bằng {replacement.name}? File cũ không khôi phục được.</span>
          {/* Cancel is the default of a question that destroys something. */}
          <Button variant="ghost" autoFocus onClick={() => setReplacement(undefined)}>
            Hủy
          </Button>
          <Button variant="danger" onClick={() => void send(replacement)}>
            Thay file
          </Button>
        </div>
      )}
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
