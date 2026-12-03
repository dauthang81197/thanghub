export function Badge({ tone, label, className }: { tone: "income" | "expense" | "muted"; label: string; className?: string }) {
  return <span className={["badge", tone, className].filter(Boolean).join(" ")}>{label}</span>;
}
