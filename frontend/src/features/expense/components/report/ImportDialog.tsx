import { useRef, useState } from "react";
import { errorMessage } from "../../../../shared/api";
import { money, signedMoney } from "../../../../shared/lib/format";
import { Button, Dialog, FormError } from "../../../../shared/ui";
import { type ImportOutcome, importWorkbook, previewImport, workbookProblem } from "../../api";
import { monthLabel } from "../../month";

/** Choose a workbook, see what it would add, then add it. Closing at any point before that changes nothing. */
export function ImportDialog({ onClose, onImported }: { onClose: () => void; onImported: (added: number) => Promise<void> }) {
  const input = useRef<HTMLInputElement>(null);
  const [chosen, setChosen] = useState<{ file: File; outcome: ImportOutcome } | null>(null);
  const [busy, setBusy] = useState<"reading" | "writing" | null>(null);
  const [error, setError] = useState<string>();
  // A slow answer about an earlier file must not replace the one now chosen.
  const latest = useRef(0);

  async function read(file: File) {
    const request = ++latest.current;
    setChosen(null);
    const problem = workbookProblem(file);
    setError(problem);
    if (problem) return;
    setBusy("reading");
    try {
      const outcome = await previewImport(file);
      if (request === latest.current) setChosen({ file, outcome });
    } catch (e) {
      if (request === latest.current) setError(errorMessage(e));
    } finally {
      if (request === latest.current) setBusy(null);
    }
  }

  async function write(file: File) {
    setBusy("writing");
    setError(undefined);
    try {
      const outcome = await importWorkbook(file);
      await onImported(outcome.added);
    } catch (e) {
      setError(errorMessage(e));
      setBusy(null);
    }
  }

  return (
    // Nothing typed here can be lost: the file stays on the person's machine.
    <Dialog title="Nhập Excel" onClose={() => busy !== "writing" && onClose()} unsaved={() => false}>
      <div className="import">
        <p className="hint">Đọc sheet "Giao dịch" với các cột Ngày, Loại, Danh mục, Số tiền, Ghi chú. File tối đa 2 MB và không được lưu lại.</p>
        <Button disabled={busy !== null} onClick={() => input.current?.click()} data-autofocus>
          {chosen ? "Chọn file khác" : "Chọn file .xlsx"}
        </Button>
        <input
          ref={input}
          type="file"
          accept=".xlsx"
          hidden
          data-testid="file xlsx"
          onChange={(ev) => {
            const file = ev.target.files?.[0];
            // Cleared so that choosing the same file again, after editing it, still counts.
            ev.target.value = "";
            if (file) void read(file);
          }}
        />
        <p role="status" className="hint">
          {busy === "reading" ? "Đang đọc file…" : ""}
        </p>
        <FormError message={error} />
        {chosen && <Preview name={chosen.file.name} outcome={chosen.outcome} />}
        <div className="import-actions">
          <Button disabled={busy === "writing"} onClick={onClose}>
            Đóng
          </Button>
          {chosen && chosen.outcome.added > 0 && (
            <Button variant="primary" disabled={busy !== null} onClick={() => void write(chosen.file)}>
              {busy === "writing" ? "Đang nhập…" : `Nhập ${chosen.outcome.added} khoản`}
            </Button>
          )}
        </div>
      </div>
    </Dialog>
  );
}

function Preview({ name, outcome }: { name: string; outcome: ImportOutcome }) {
  const { added, duplicates, newCategories, problems, months } = outcome;
  return (
    <section aria-label="Xem trước">
      <p>
        <strong>{name}</strong>: {added} khoản mới, {duplicates} khoản đã có, {problems.length} dòng lỗi.
      </p>
      {added === 0 && <p>Không có khoản nào mới để nhập.</p>}
      {newCategories.length > 0 && <p>Sẽ tạo danh mục: {newCategories.join(", ")}.</p>}
      {problems.length > 0 && (
        <>
          <h3>Dòng không nhập được</h3>
          <ul className="problems" aria-label="Dòng không nhập được">
            {problems.map((p) => (
              <li key={p.row}>
                Dòng {p.row}: {p.reason}
              </li>
            ))}
          </ul>
        </>
      )}
      {months.length > 0 && (
        <>
          <h3>Tổng trong file</h3>
          <ul className="import-months" aria-label="Tổng trong file">
            {months.map((m) => (
              <li key={m.month}>
                <strong>Tháng {monthLabel(m.month)}</strong> · {m.rows} dòng, {m.added} mới
                <span className="money">
                  Thu {money(m.income)} · Chi {money(m.expense)} · Tiết kiệm {signedMoney(m.netSaving)}
                </span>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
