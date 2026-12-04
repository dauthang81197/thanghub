import { type FormEvent, useRef, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Button, ConfirmActions, FormError, TextField } from "../../../shared/ui";
import type { Column } from "../api";
import { type ColumnInfo, KIND_NAMES } from "../labels";
import { NOT_SENT, type TaskActions } from "../useTasks";
import { ColumnValues } from "./ColumnValues";

/** What can be done with one column: hide it, edit its values, and, for an added one, rename or delete it. */
export function ColumnMenu({ column, actions, onDeleted }: { column: ColumnInfo; actions: TaskActions; onDeleted: () => void }) {
  const [error, setError] = useState<string>();
  const hidden = actions.hidden.includes(column.key);
  const fail = (e: unknown) => setError(errorMessage(e, NOT_SENT));

  return (
    <div className="column-menu">
      <FormError message={error} />
      <div className="column-tools">
        {column.custom && <span className="muted">Kiểu: {KIND_NAMES[column.custom.kind]}</span>}
        <Button
          onClick={() => {
            setError(undefined);
            actions.hideColumn(column.key, !hidden).catch(fail);
          }}
        >
          {hidden ? "Hiện cột" : "Ẩn cột"}
        </Button>
        {hidden && <span className="muted">Cột đang ẩn.</span>}
      </div>
      {column.custom && <Rename column={column.custom} actions={actions} />}
      {column.property && <ColumnValues property={column.property} actions={actions} />}
      {column.custom && <Delete column={column.custom} actions={actions} onDeleted={onDeleted} onError={fail} />}
    </div>
  );
}

function Rename({ column, actions }: { column: Column; actions: TaskActions }) {
  const [draft, setDraft] = useState<string>();
  const [error, setError] = useState<string>();
  const sending = useRef(false);
  const changed = draft !== undefined && draft.trim() !== column.name;

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!changed || sending.current) return;
    sending.current = true;
    setError(undefined);
    actions
      .renameColumn(column.id, draft)
      .then(() => setDraft(undefined))
      .catch((err) => setError(errorMessage(err, NOT_SENT)))
      .finally(() => (sending.current = false));
  }

  return (
    <form className="value-add" aria-label="Đổi tên cột" onSubmit={submit} noValidate>
      <TextField label="Tên cột" {...(changed ? { "data-unsent": true } : {})} value={draft ?? column.name} onValueChange={setDraft} error={error} />
      <Button type="submit">Đổi tên</Button>
    </form>
  );
}

function Delete({ column, actions, onDeleted, onError }: { column: Column; actions: TaskActions; onDeleted: () => void; onError: (e: unknown) => void }) {
  const confirm = useConfirm();
  /** How many tasks hold something in the column, counted while its deletion is asked about. */
  const [used, setUsed] = useState<number>();
  const [sending, setSending] = useState(false);

  function ask() {
    setUsed(undefined);
    confirm.ask();
    actions.countColumn(column.id).then(setUsed, (e) => {
      confirm.cancel();
      onError(e);
    });
  }

  function remove() {
    setSending(true);
    actions.removeColumn(column.id).then(onDeleted, (e) => {
      setSending(false);
      confirm.cancel();
      onError(e);
    });
  }

  const question =
    used === undefined
      ? "Đang đếm task…"
      : `Xóa cột "${column.name}"? ${used ? `${used} task đang có giá trị.` : "Chưa task nào có giá trị."} Không khôi phục được.`;

  return (
    <div className="column-delete">
      <ConfirmActions
        confirm={{ ...confirm, ask }}
        question={question}
        deleteLabel="Xóa cột"
        confirmLabel="Xóa"
        confirmAriaLabel={`Xác nhận xóa cột ${column.name}`}
        cancelLabel="Hủy"
        busy={used === undefined || sending}
        onConfirm={remove}
      />
    </div>
  );
}
