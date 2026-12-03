import { Button } from "./Button";

/** A row of views or filters; the chosen one is marked as current. */
export function NavTabs<T extends string>({
  options,
  value,
  onChange,
  label,
  className,
}: {
  options: { value: T; label: string }[];
  value: T;
  onChange: (value: T) => void;
  label?: string;
  className?: string;
}) {
  return (
    <div className={["tabs", className].filter(Boolean).join(" ")} role={label ? "group" : undefined} aria-label={label}>
      {options.map((o) => (
        <Button key={o.value} variant="ghost" aria-current={value === o.value ? "page" : undefined} onClick={() => onChange(o.value)}>
          {o.label}
        </Button>
      ))}
    </div>
  );
}
