import { money } from "../../lib/format";
import { TextField, type TextFieldProps } from "./TextField";

/** Under a money field: the typed digits with thousands separators. Silent for anything else. */
function AmountPreview({ value }: { value: string }) {
  const text = value.trim();
  if (!/^\d+(\.\d{1,2})?$/.test(text) || Number(text) < 1000) return null;
  return <p className="hint money">= {money(text)}</p>;
}

export function MoneyField(props: TextFieldProps) {
  return <TextField inputMode="decimal" autoComplete="off" {...props} className="money" below={<AmountPreview value={props.value} />} />;
}
