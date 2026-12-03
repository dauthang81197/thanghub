import Autocomplete from "@mui/material/Autocomplete";
import TextField from "@mui/material/TextField";
import { type SyntheticEvent, useRef, useState } from "react";
import { errorMessage } from "../../api";
import { ColorBadge } from "../ColorBadge";
import { Field, type FieldProps } from "./Field";

export type Choice = { value: string; label: string; color: string };
type Item = Choice & { create?: string };

const same = (a: string, b: string) => a.trim().toLowerCase() === b.trim().toLowerCase();

/** Pick one or several coloured values by typing; a name that does not exist yet can be created on the spot. */
export function ChoiceField({
  options,
  value,
  multiple,
  onValueChange,
  onCreate,
  onFailure,
  autoFocus,
  "aria-label": ariaLabel,
  error,
  ...field
}: FieldProps & {
  options: Choice[];
  value: string[];
  multiple?: boolean;
  onValueChange: (value: string[]) => void;
  onCreate: (name: string) => Promise<string>;
  /** Tells why a value could not be created, instead of under this field (which may be gone by then). */
  onFailure?: (message: string) => void;
  autoFocus?: boolean;
  "aria-label"?: string;
}) {
  const [failure, setFailure] = useState<string>();
  const chosen = value.flatMap((id) => options.filter((o) => o.value === id));

  // What is chosen now, for when creating a value took a while.
  const latest = useRef(value);
  latest.current = value;

  /** Two things MUI does on its own that would drop a value nobody asked to drop. */
  function accidental(e: SyntheticEvent, reason: string) {
    // Erasing the text of a single choice, on the way to typing another one.
    if (!multiple && reason === "clear") return e.type !== "click";
    // Enter on the typed name of a value already chosen.
    return reason === "removeOption" && (e as { key?: string }).key === "Enter" && !!(e.target as HTMLInputElement).value?.trim();
  }

  async function choose(next: Item[]) {
    const wanted = next.find((i) => i.create !== undefined);
    const kept = next.filter((i) => i.create === undefined).map((i) => i.value);
    try {
      if (wanted) {
        const id = await onCreate(wanted.create!);
        onValueChange(multiple ? [...latest.current.filter((k) => k !== id), id] : [id]);
      } else {
        onValueChange(kept);
      }
      setFailure(undefined);
    } catch (e) {
      (onFailure ?? setFailure)(errorMessage(e, "Không tạo được giá trị mới, hãy thử lại."));
    }
  }

  return (
    <Field {...field} error={failure ?? error}>
      {(control) => (
        <>
          <Autocomplete<Item, boolean>
            id={control.id}
            multiple={multiple}
            openOnFocus
            autoHighlight
            disableCloseOnSelect={multiple}
            options={options as Item[]}
            value={multiple ? chosen : (chosen[0] ?? null)}
            getOptionLabel={(o) => o.label}
            isOptionEqualToValue={(o, v) => o.value === v.value}
            noOptionsText="Gõ tên để tạo giá trị mới"
            filterOptions={(all, state) => {
              const typed = state.inputValue.trim();
              // A single choice shows its own name in the box; that is not a search.
              const searching = typed !== "" && !(!multiple && chosen[0] && typed === chosen[0].label);
              if (!searching) return all;
              const found = all.filter((o) => o.label.toLowerCase().includes(typed.toLowerCase()));
              found.sort((a, b) => Number(same(b.label, typed)) - Number(same(a.label, typed)));
              return all.some((o) => same(o.label, typed))
                ? found
                : [...found, { value: "", label: `Tạo "${typed}"`, color: "gray", create: typed }];
            }}
            renderOption={({ key, ...props }, o) => (
              <li key={key} {...props}>
                {o.create === undefined ? <ColorBadge color={o.color} label={o.label} /> : o.label}
              </li>
            )}
            onChange={(e, next, reason) => {
              if (!accidental(e, reason)) void choose(Array.isArray(next) ? next : next ? [next] : []);
            }}
            renderInput={(params) => (
              <TextField
                {...params}
                autoFocus={autoFocus}
                slotProps={{
                  ...params.slotProps,
                  htmlInput: { ...params.slotProps.htmlInput, "aria-label": ariaLabel, "aria-describedby": control["aria-describedby"] },
                }}
              />
            )}
          />
          {/* Lets a dialog notice that the choice changed. */}
          <input type="hidden" value={value.join()} readOnly />
        </>
      )}
    </Field>
  );
}
