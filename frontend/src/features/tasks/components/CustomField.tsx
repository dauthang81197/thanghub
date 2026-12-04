import { CheckField, ChoiceField, TextField } from "../../../shared/ui";
import type { Column, Value, When } from "../api";
import { choicesOf, showNumber, whenOf } from "../labels";
import type { TaskActions } from "../useTasks";

/** What the inputs of one added column hold while the form is open. */
export type Draft = string | boolean | string[] | { date: string; time: string };

export function draftOf(column: Column, value: Value | undefined): Draft {
  switch (column.kind) {
    case "checkbox":
      return value === true;
    case "date": {
      const when = value as When | undefined;
      return { date: when?.date ?? "", time: when?.time ?? "" };
    }
    case "multi":
      return (value as string[] | undefined) ?? [];
    case "select":
      return value ? [value as string] : [];
    case "number":
      return showNumber((value as string | undefined) ?? "");
    default:
      return (value as string | undefined) ?? "";
  }
}

/** What a draft means as a cell; null empties it. */
export function valueOf(column: Column, draft: Draft): Value | null {
  if (column.kind === "checkbox") return draft as boolean;
  if (column.kind === "date") {
    const { date, time } = draft as { date: string; time: string };
    return whenOf(date, time);
  }
  if (column.kind === "multi") return draft as string[];
  if (column.kind === "select") return (draft as string[])[0] ?? null;
  return (draft as string).trim() || null;
}

export function CustomField({
  column,
  draft,
  stored,
  error,
  onChange,
  actions,
}: {
  column: Column;
  draft: Draft;
  stored: Value | undefined;
  error?: string;
  onChange: (draft: Draft) => void;
  actions: TaskActions;
}) {
  if (column.kind === "checkbox") {
    return (
      <div className="task-check">
        <CheckField label={column.name} checked={draft as boolean} onCheckedChange={onChange} />
      </div>
    );
  }
  if (column.kind === "date") {
    const when = draft as { date: string; time: string };
    return (
      <div className="date-pair" data-field={`values.${column.id}`}>
        <TextField error={error} label={column.name} type="date" value={when.date} onValueChange={(date) => onChange({ ...when, date })} />
        <TextField label={`Giờ của ${column.name}`} type="time" value={when.time} onValueChange={(time) => onChange({ ...when, time })} />
      </div>
    );
  }
  if (column.kind === "select" || column.kind === "multi") {
    const multiple = column.kind === "multi";
    return (
      <ChoiceField
        label={column.name}
        error={error}
        multiple={multiple}
        options={choicesOf(actions.options, column.id)}
        value={draft as string[]}
        onValueChange={onChange}
        onCreate={(name) => actions.createOption(column.id, name)}
      />
    );
  }
  const link = column.kind === "link" && typeof stored === "string" ? stored : undefined;
  return (
    <TextField
      label={column.name}
      error={error}
      rows={column.kind === "text" ? 3 : undefined}
      inputMode={column.kind === "number" ? "decimal" : column.kind === "link" ? "url" : undefined}
      value={draft as string}
      onValueChange={onChange}
      below={
        link && (
          <a className="cell-link" href={link} target="_blank" rel="noreferrer">
            Mở link
          </a>
        )
      }
    />
  );
}
