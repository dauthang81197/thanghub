import OutlinedInput from "@mui/material/OutlinedInput";
import type { InputHTMLAttributes } from "react";
import { Field, type FieldProps } from "./Field";

export type TextFieldProps = FieldProps &
  Omit<InputHTMLAttributes<HTMLInputElement>, "id" | "className" | "value" | "onChange" | "size"> & {
    value: string;
    onValueChange: (value: string) => void;
    /** Give a number of rows to get a multi-line field. */
    rows?: number;
    autoFocusInDialog?: boolean;
  };

export function TextField({ label, error, hint, below, id, className, value, onValueChange, rows, type, autoFocus, autoFocusInDialog, ...input }: TextFieldProps) {
  return (
    <Field label={label} error={error} hint={hint} below={below} id={id} className={className}>
      {(control) => (
        <OutlinedInput
          id={control.id}
          type={type}
          value={value}
          autoFocus={autoFocus}
          multiline={rows !== undefined}
          rows={rows}
          onChange={(e) => onValueChange(e.target.value)}
          slotProps={{ input: { ...input, ...control, "data-autofocus": autoFocusInDialog || undefined } as object }}
        />
      )}
    </Field>
  );
}
