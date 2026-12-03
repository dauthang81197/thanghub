import { type FocusEvent, type KeyboardEvent, type ReactNode, useEffect, useId, useRef, useState } from "react";
import { ChoiceField, ColorBadge, SelectField } from "../../../shared/ui";
import type { Option, Property, When } from "../api";
import { choicesOf, showWhen, valuesOf, whenOf } from "../labels";

/**
 * A cell that is only text until it is pressed, so a long table mounts no editors. A refused change is
 * told under the cell, which by then shows the stored value again.
 */
function Cell({
  label,
  display,
  autoEdit,
  children,
}: {
  label: string;
  display: ReactNode;
  autoEdit?: boolean;
  children: (close: () => void, commit: (change: () => Promise<void>) => void, fail: (message: string) => void) => ReactNode;
}) {
  const [editing, setEditing] = useState(!!autoEdit);
  const [error, setError] = useState<string>();
  const opener = useRef<HTMLButtonElement>(null);
  const refocus = useRef(false);
  const valueId = useId();

  useEffect(() => {
    // Give the focus back only when closing left it nowhere; never take it from where the person went.
    const lost = !document.activeElement || document.activeElement === document.body;
    if (!editing && refocus.current && lost) opener.current?.focus();
    refocus.current = false;
  }, [editing]);

  const close = () => setEditing(false);
  const commit = (change: () => Promise<void>) => {
    setError(undefined);
    change().catch((e: Error) => setError(e.message));
  };

  return (
    <td>
      {editing ? (
        <div
          className="cell-editor"
          onKeyDownCapture={(e) => {
            if (e.key === "Escape" || e.key === "Enter") refocus.current = true;
          }}
        >
          {children(close, commit, setError)}
        </div>
      ) : (
        <button type="button" ref={opener} className="cell" aria-label={label} aria-describedby={valueId} onClick={() => setEditing(true)}>
          <span id={valueId}>{display}</span>
        </button>
      )}
      {error && (
        <p role="alert" className="err">
          {error}
        </p>
      )}
    </td>
  );
}

const leaves = (e: FocusEvent<HTMLElement>) => !e.currentTarget.contains(e.relatedTarget as Node | null);

/** Typing: Enter or leaving saves, Escape drops what was typed. In a long text Shift+Enter makes a new line. */
function TextEditor({ label, initial, long, onDone }: { label: string; initial: string; long?: boolean; onDone: (value: string | null) => void }) {
  const [value, setValue] = useState(initial);
  const done = useRef(false);
  const finish = (result: string | null) => {
    if (done.current) return;
    done.current = true;
    onDone(result);
  };
  const props = {
    className: "cell-input",
    "aria-label": label,
    value,
    autoFocus: true,
    onChange: (e: { target: { value: string } }) => setValue(e.target.value),
    onBlur: () => finish(value),
    onKeyDown: (e: KeyboardEvent) => {
      // Enter while composing Vietnamese input only accepts the composition.
      if (e.nativeEvent.isComposing) return;
      if (e.key === "Escape") finish(null);
      if (e.key === "Enter" && !(long && e.shiftKey)) {
        e.preventDefault();
        finish(value);
      }
    },
  };
  return long ? <textarea rows={3} {...props} /> : <input {...props} />;
}

export function TextCell({
  label,
  value,
  long,
  autoEdit,
  onSave,
}: {
  label: string;
  value: string;
  long?: boolean;
  autoEdit?: boolean;
  onSave: (value: string) => Promise<void>;
}) {
  return (
    <Cell label={label} autoEdit={autoEdit} display={<span className="cell-text">{value}</span>}>
      {(close, commit) => (
        <TextEditor
          label={label}
          initial={value}
          long={long}
          onDone={(next) => {
            close();
            if (next !== null && next.trim() !== value) commit(() => onSave(next.trim()));
          }}
        />
      )}
    </Cell>
  );
}

export function SelectCell({
  label,
  options,
  property,
  value,
  optional,
  onSave,
}: {
  label: string;
  options: Option[];
  property: Property;
  value: string | null;
  optional?: boolean;
  onSave: (value: string | null) => Promise<void>;
}) {
  const chosen = valuesOf(options, property).find((o) => o.id === value);
  const list = choicesOf(options, property);
  return (
    <Cell label={label} display={chosen && <ColorBadge color={chosen.color} label={chosen.name} />}>
      {(close, commit) => (
        <div
          ref={(node) => {
            const select = node?.querySelector("select");
            if (select && !node!.contains(document.activeElement)) select.focus();
          }}
          onBlur={(e) => leaves(e) && close()}
          onKeyDown={(e) => e.key === "Escape" && close()}
        >
          <SelectField
            aria-label={label}
            options={optional ? [{ value: "", label: "—" }, ...list] : list}
            value={value ?? ""}
            onValueChange={(next) => {
              close();
              commit(() => onSave(next || null));
            }}
          />
        </div>
      )}
    </Cell>
  );
}

export function ChoiceCell({
  label,
  options,
  property,
  value,
  multiple,
  onSave,
  onCreate,
}: {
  label: string;
  options: Option[];
  property: Property;
  value: string[];
  multiple?: boolean;
  onSave: (value: string[]) => Promise<void>;
  onCreate: (name: string) => Promise<string>;
}) {
  const chosen = value.flatMap((id) => options.filter((o) => o.id === id));
  return (
    <Cell
      label={label}
      display={
        <span className="cell-badges">
          {chosen.map((o) => (
            <ColorBadge key={o.id} color={o.color} label={o.name} />
          ))}
        </span>
      }
    >
      {(close, commit, fail) => (
        <div onBlur={(e) => leaves(e) && close()} onKeyDown={(e) => e.key === "Escape" && close()}>
          <ChoiceField
            onFailure={fail}
            aria-label={label}
            autoFocus
            multiple={multiple}
            options={choicesOf(options, property)}
            value={value}
            onCreate={onCreate}
            onValueChange={(next) => {
              if (!multiple) close();
              commit(() => onSave(next));
            }}
          />
        </div>
      )}
    </Cell>
  );
}

function DateEditor({ label, initial, onDone }: { label: string; initial: When | null; onDone: (value: When | null | undefined) => void }) {
  const [date, setDate] = useState(initial?.date ?? "");
  const [time, setTime] = useState(initial?.time ?? "");
  const done = useRef(false);
  const box = useRef<HTMLDivElement>(null);
  const finish = (result: When | null | undefined) => {
    if (done.current) return;
    done.current = true;
    onDone(result);
  };
  // A half-typed date reads as empty; send it on to be refused rather than clear the cell.
  const typed = () => {
    const half = [...(box.current?.querySelectorAll("input") ?? [])].some((i) => i.validity.badInput);
    return half ? { date: "?", time: null } : whenOf(date, time);
  };
  return (
    <div
      ref={box}
      className="date-editor"
      onBlur={(e) => leaves(e) && finish(typed())}
      onKeyDown={(e) => {
        if (e.key === "Escape") finish(undefined);
        if (e.key === "Enter" && (e.target as HTMLElement).tagName === "INPUT") {
          // Otherwise the same key press activates the cell that gets the focus back, and reopens it.
          e.preventDefault();
          finish(typed());
        }
      }}
    >
      <input className="cell-input" type="date" aria-label={`${label}: ngày`} value={date} autoFocus onChange={(e) => setDate(e.target.value)} />
      <input className="cell-input" type="time" aria-label={`${label}: giờ`} value={time} onChange={(e) => setTime(e.target.value)} />
      {/* Safari does not focus a pressed button, which would save and close before the click lands. */}
      <button type="button" className="cell-clear" onMouseDown={(e) => e.preventDefault()} onClick={() => finish(null)}>
        Xóa ngày
      </button>
    </div>
  );
}

export function DateCell({ label, value, onSave }: { label: string; value: When | null; onSave: (value: When | null) => Promise<void> }) {
  return (
    <Cell label={label} display={<span className="cell-date">{showWhen(value)}</span>}>
      {(close, commit) => (
        <DateEditor
          label={label}
          initial={value}
          onDone={(next) => {
            close();
            if (next !== undefined && showWhen(next) !== showWhen(value)) commit(() => onSave(next));
          }}
        />
      )}
    </Cell>
  );
}
