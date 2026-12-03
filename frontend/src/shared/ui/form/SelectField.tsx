import NativeSelect from "@mui/material/NativeSelect";
import OutlinedInput from "@mui/material/OutlinedInput";
import { Field, type FieldProps } from "./Field";

/** A native select, so phones use their own picker. */
export function SelectField<T extends string>({
  options,
  value,
  onValueChange,
  "aria-label": ariaLabel,
  ...field
}: FieldProps & {
  options: { value: T; label: string }[];
  value: T;
  onValueChange: (value: T) => void;
  "aria-label"?: string;
}) {
  return (
    <Field {...field}>
      {(control) => (
        <NativeSelect
          value={value}
          onChange={(e) => onValueChange(e.target.value as T)}
          input={<OutlinedInput />}
          inputProps={{ ...control, "aria-label": ariaLabel }}
        >
          {options.map((o) => (
            <option key={o.value} value={o.value}>
              {o.label}
            </option>
          ))}
        </NativeSelect>
      )}
    </Field>
  );
}
