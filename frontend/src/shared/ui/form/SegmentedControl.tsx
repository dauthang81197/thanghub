import FormHelperText from "@mui/material/FormHelperText";
import ToggleButton from "@mui/material/ToggleButton";
import ToggleButtonGroup from "@mui/material/ToggleButtonGroup";
import { useId } from "react";

/** A choice between a few options, all visible at once. */
export function SegmentedControl<T extends string>({
  label,
  options,
  value,
  onValueChange,
  error,
}: {
  label: string;
  options: { value: T; label: string }[];
  value: T;
  onValueChange: (value: T) => void;
  error?: string;
}) {
  const labelId = useId();
  return (
    <div className="field">
      <span className="MuiFormLabel-root segmented-label" id={labelId}>
        {label}
      </span>
      <ToggleButtonGroup fullWidth exclusive color="primary" size="small" aria-labelledby={labelId} value={value} onChange={(_e, next: T | null) => next && onValueChange(next)}>
        {options.map((o) => (
          <ToggleButton key={o.value} value={o.value}>
            {o.label}
          </ToggleButton>
        ))}
      </ToggleButtonGroup>
      {error && (
        <FormHelperText error role="alert">
          {error}
        </FormHelperText>
      )}
    </div>
  );
}
