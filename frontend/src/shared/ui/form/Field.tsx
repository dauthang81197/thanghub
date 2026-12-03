import FormControl from "@mui/material/FormControl";
import FormHelperText from "@mui/material/FormHelperText";
import FormLabel from "@mui/material/FormLabel";
import { type ReactNode, useId } from "react";

export type FieldProps = {
  /** Shown above the control. Without it, give the control an `aria-label`. */
  label?: ReactNode;
  error?: string;
  hint?: ReactNode;
  /** Extra content right under the control. */
  below?: ReactNode;
  id?: string;
  className?: string;
};

/** Label, control, hint and error, wired together for screen readers. */
export function Field({
  label,
  error,
  hint,
  below,
  id,
  className,
  children,
}: FieldProps & { children: (control: { id: string; "aria-describedby"?: string; "aria-invalid"?: true }) => ReactNode }) {
  const generated = useId();
  const controlId = id ?? generated;
  const hintId = `${controlId}-hint`;
  const errorId = `${controlId}-error`;
  const describedBy = [error && errorId, hint && hintId].filter(Boolean).join(" ") || undefined;
  return (
    <FormControl fullWidth error={!!error} className={["field", className].filter(Boolean).join(" ")}>
      {label && <FormLabel htmlFor={controlId}>{label}</FormLabel>}
      {children({ id: controlId, "aria-describedby": describedBy, "aria-invalid": error ? true : undefined })}
      {below}
      {hint && <FormHelperText id={hintId}>{hint}</FormHelperText>}
      {error && (
        <FormHelperText id={errorId} role="alert">
          {error}
        </FormHelperText>
      )}
    </FormControl>
  );
}
