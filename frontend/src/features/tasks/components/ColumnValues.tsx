import { type FormEvent, useRef, useState } from "react";
import { errorMessage, FieldError, isGone } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Button, CheckField, ColorBadge, ConfirmActions, FormError, SelectField, TextField } from "../../../shared/ui";
import type { Option, Property } from "../api";
import { COLOR_NAMES, valuesOf } from "../labels";
import { NOT_SENT, type TaskActions } from "../useTasks";

const COLORS = Object.entries(COLOR_NAMES).map(([value, label]) => ({ value, label }));

type Run = (change: () => Promise<void>, onError?: (e: unknown) => void) => Promise<boolean>;

/** The values of one choice column, built in or added, each editable in place; every change is saved as it is made. */
export function ColumnValues({ property, actions }: { property: Property; actions: TaskActions }) {
  const values = valuesOf(actions.options, property);
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const inFlight = useRef<Promise<unknown>>(Promise.resolve());

  /** One change at a time, in the order they were asked for. */
  const run: Run = (change, onError) => {
    const result = inFlight.current.then(async () => {
      setBusy(true);
      try {
        await change();
        setError(undefined);
        return true;
      } catch (e) {
        if (onError) onError(e);
        else setError(errorMessage(e, NOT_SENT));
        return false;
      } finally {
        setBusy(false);
      }
    });
    inFlight.current = result;
    return result;
  };

  return (
    <div className="values">
      <FormError message={error} />
      {values.length === 0 && <p className="muted">Cột này chưa có giá trị nào.</p>}
      <ul aria-label="Các giá trị">
        {values.map((o, i) => (
          <ValueRow
            key={o.id}
            option={o}
            others={values.filter((x) => x.id !== o.id)}
            first={i === 0}
            last={i === values.length - 1}
            actions={actions}
            run={run}
            busy={busy}
            onGone={setError}
          />
        ))}
      </ul>
      <AddValue property={property} actions={actions} run={run} />
    </div>
  );
}

function ValueRow({
  option,
  others,
  first,
  last,
  actions,
  run,
  busy,
  onGone,
}: {
  option: Option;
  others: Option[];
  first: boolean;
  last: boolean;
  actions: TaskActions;
  run: Run;
  busy: boolean;
  /** This row is about to leave with its value, so the reason has to be told by the column. */
  onGone: (message: string) => void;
}) {
  const status = option.property === "status";
  const only = status && others.length === 0;
  const [draft, setDraft] = useState<string>();
  const [nameError, setNameError] = useState<string>();
  /** How many tasks use the value, while its deletion is being asked about. */
  const [used, setUsed] = useState<number>();
  const [replacement, setReplacement] = useState("");
  const confirm = useConfirm();
  const sending = useRef<string | undefined>(undefined);
  const { name } = option;

  /** Called by Enter and again by leaving the field; the same name goes out once. */
  function rename() {
    const next = draft?.trim();
    if (next === undefined || next === name) return setDraft(undefined);
    if (sending.current === next) return;
    sending.current = next;
    setNameError(undefined);
    void run(
      () => actions.changeValue(option.id, { name: next }).then(() => {}),
      (e) => (isGone(e) ? onGone : setNameError)(errorMessage(e, NOT_SENT)),
    ).then(() => {
      sending.current = undefined;
      // Keep what was typed while this name was on its way.
      setDraft((typed) => (typed?.trim() === next ? undefined : typed));
    });
  }

  const change = (patch: Parameters<TaskActions["changeValue"]>[1]) => void run(() => actions.changeValue(option.id, patch).then(() => {}));

  function ask() {
    setReplacement("");
    setUsed(undefined);
    confirm.ask();
    void run(async () => setUsed(await actions.valueUsage(option.id))).then((counted) => {
      if (!counted) confirm.cancel();
    });
  }

  // The one picked may have been deleted while this question was open.
  const picked = others.some((o) => o.id === replacement) || replacement === "none" ? replacement : "";

  function remove() {
    void run(() => actions.removeValue(option.id, used ? picked : undefined)).then((done) => {
      // Tasks may have started using it since it was counted; ask again with the new number.
      if (!done) void actions.valueUsage(option.id).then(setUsed, () => {});
    });
  }

  const replacements = [
    { value: "", label: "Chọn…" },
    ...others.map((o) => ({ value: o.id, label: o.name })),
    ...(status ? [] : [{ value: "none", label: "Để trống" }]),
  ];

  return (
    <li aria-label={name}>
      <div className="value-main">
        <ColorBadge color={option.color} label={name} />
        {status && first && <span className="value-default">Mặc định</span>}
      </div>
      <div className="value-edit">
        <TextField
          className="value-name"
          aria-label={`Tên của ${name}`}
          {...(draft !== undefined && draft.trim() !== name ? { "data-unsent": true } : {})}
          value={draft ?? name}
          error={nameError}
          onValueChange={setDraft}
          onBlur={rename}
          onKeyDown={(e) => {
            if (e.nativeEvent.isComposing) return;
            if (e.key === "Enter") {
              e.preventDefault();
              rename();
            }
            if (e.key === "Escape" && draft !== undefined) {
              // Drops what was typed without closing the dialog.
              e.stopPropagation();
              setDraft(undefined);
              setNameError(undefined);
            }
          }}
        />
        <SelectField className="value-color" aria-label={`Màu của ${name}`} options={COLORS} value={option.color} onValueChange={(color) => change({ color })} />
        {status && <CheckField label="Xong" aria-label={`${name} tính là xong`} checked={option.done} onCheckedChange={(done) => change({ done })} />}
      </div>
      <div className="value-acts">
        {!confirm.asking && (
          <>
            <Button variant="ghost" aria-label={`Chuyển ${name} lên`} disabled={first} onClick={() => change({ move: "up" })}>
              ↑
            </Button>
            <Button variant="ghost" aria-label={`Chuyển ${name} xuống`} disabled={last} onClick={() => change({ move: "down" })}>
              ↓
            </Button>
          </>
        )}
        {only ? (
          <span className="muted">Phải còn ít nhất một trạng thái.</span>
        ) : (
          <div className={confirm.asking ? "value-delete" : undefined}>
            {confirm.asking && used === undefined && <span className="confirm-question">Đang đếm task…</span>}
            {confirm.asking && !!used && (
              <SelectField label={`Có ${used} task đang dùng. Chuyển sang:`} aria-label="Giá trị thay thế" options={replacements} value={picked} onValueChange={setReplacement} />
            )}
            <ConfirmActions
              confirm={{ ...confirm, ask }}
              question={`Xóa "${name}"? Không khôi phục được.`}
              deleteAriaLabel={`Xóa giá trị ${name}`}
              confirmLabel="Xóa"
              confirmAriaLabel={`Xác nhận xóa ${name}`}
              cancelLabel="Hủy"
              busy={busy || used === undefined || (used > 0 && !picked)}
              onConfirm={remove}
            />
          </div>
        )}
      </div>
    </li>
  );
}

function AddValue({ property, actions, run }: { property: Property; actions: TaskActions; run: Run }) {
  const [name, setName] = useState("");
  const [error, setError] = useState<string>();

  const sending = useRef(false);

  function submit(e: FormEvent) {
    e.preventDefault();
    if (sending.current) return;
    sending.current = true;
    setError(undefined);
    void run(
      async () => {
        if (!name.trim()) throw new FieldError("name", "Tên không được để trống");
        await actions.addValue(property, name);
        setName("");
      },
      (err) => setError(errorMessage(err, NOT_SENT)),
    ).then(() => {
      sending.current = false;
    });
  }

  return (
    <form className="value-add" aria-label="Thêm giá trị" onSubmit={submit} noValidate>
      <TextField label="Thêm giá trị" {...(name.trim() ? { "data-unsent": true } : {})} value={name} onValueChange={setName} error={error} />
      <Button type="submit" variant="primary">
        Thêm
      </Button>
    </form>
  );
}
