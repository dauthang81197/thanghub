import type { Column, Task, Value, When } from "../api";
import { nameOf, showNumber } from "../labels";
import type { TaskActions } from "../useTasks";
import { CheckCell, ChoiceCell, DateCell, LinkCell, TextCell } from "./cells";

/** The cell of one task in a column the owner added. */
export function CustomCell({ column, task, actions }: { column: Column; task: Task; actions: TaskActions }) {
  const label = `${column.name} của ${nameOf(task.title)}`;
  const value = task.values?.[column.id];
  const save = (next: Value | null) => actions.save(task.id, { values: { [column.id]: next } });
  const text = typeof value === "string" ? value : "";

  switch (column.kind) {
    case "checkbox":
      return <CheckCell label={label} checked={value === true} onSave={save} />;
    case "date":
      return <DateCell label={label} value={(value as When | undefined) ?? null} onSave={save} />;
    case "link":
      return <LinkCell label={label} value={text} onSave={save} />;
    case "select":
    case "multi": {
      const multiple = column.kind === "multi";
      return (
        <ChoiceCell
          label={label}
          options={actions.options}
          property={column.id}
          multiple={multiple}
          value={multiple ? ((value as string[] | undefined) ?? []) : text ? [text] : []}
          onSave={(chosen) => save(multiple ? chosen : (chosen[0] ?? null))}
          onCreate={(name) => actions.createOption(column.id, name)}
        />
      );
    }
    default:
      return <TextCell label={label} value={column.kind === "number" ? showNumber(text) : text} long={column.kind === "text"} onSave={save} />;
  }
}
