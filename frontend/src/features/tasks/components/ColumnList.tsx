import { type FormEvent, useRef, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { Button, CheckField, FormError, SelectField, TextField } from "../../../shared/ui";
import type { Kind } from "../api";
import { allColumns, KIND_NAMES } from "../labels";
import { NOT_SENT, type TaskActions } from "../useTasks";

const KINDS = Object.entries(KIND_NAMES).map(([value, label]) => ({ value, label }));

/** Every column with whether it shows, and a new one. Task name always shows, so it is not listed. */
export function ColumnList({ actions, onColumn }: { actions: TaskActions; onColumn: (key: string) => void }) {
  const [error, setError] = useState<string>();
  return (
    <>
      <FormError message={error} />
      <ul className="column-list" aria-label="Các cột">
        {allColumns(actions.columns, actions.linked)
          .filter((c) => c.key !== "title")
          .map((c) => (
            <li key={c.key}>
              <Button onClick={() => onColumn(c.key)}>{c.name}</Button>
              <CheckField
                label="Hiện"
                aria-label={`Hiện cột ${c.name}`}
                checked={!actions.hidden.includes(c.key)}
                onCheckedChange={(shown) => {
                  setError(undefined);
                  actions.hideColumn(c.key, !shown).catch((e) => setError(errorMessage(e, NOT_SENT)));
                }}
              />
            </li>
          ))}
      </ul>
      <AddColumn actions={actions} />
    </>
  );
}

function AddColumn({ actions }: { actions: TaskActions }) {
  const [name, setName] = useState("");
  const [kind, setKind] = useState<Kind>("text");
  const [error, setError] = useState<{ field?: string; message: string }>();
  const sending = useRef(false);

  function submit(e: FormEvent) {
    e.preventDefault();
    if (sending.current) return;
    sending.current = true;
    setError(undefined);
    actions
      .addColumn(name, kind)
      .then(() => setName(""))
      .catch((err) => setError({ field: err.field, message: errorMessage(err, NOT_SENT) }))
      .finally(() => (sending.current = false));
  }

  return (
    <form className="column-add" aria-label="Thêm cột" onSubmit={submit} noValidate>
      <TextField
        label="Tên cột mới"
        {...(name.trim() ? { "data-unsent": true } : {})}
        value={name}
        onValueChange={setName}
        error={error?.field === "name" ? error.message : undefined}
      />
      <SelectField label="Kiểu" options={KINDS} value={kind} onValueChange={(next) => setKind(next as Kind)} />
      <FormError message={error && error.field !== "name" ? error.message : undefined} />
      <Button type="submit" variant="primary">
        Thêm cột
      </Button>
    </form>
  );
}
