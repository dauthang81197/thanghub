import Checkbox from "@mui/material/Checkbox";
import FormControlLabel from "@mui/material/FormControlLabel";

/** One thing that is on or off, with its word next to the box. */
export function CheckField({
  label,
  checked,
  onCheckedChange,
  disabled,
  "aria-label": ariaLabel,
}: {
  label: string;
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
  disabled?: boolean;
  "aria-label"?: string;
}) {
  return (
    <FormControlLabel
      label={label}
      disabled={disabled}
      control={<Checkbox checked={checked} onChange={(e) => onCheckedChange(e.target.checked)} slotProps={{ input: { "aria-label": ariaLabel } }} />}
    />
  );
}
