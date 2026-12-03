export const BADGE_COLORS = ["gray", "purple", "blue", "green", "amber", "pink"] as const;

/** A coloured value of a choice column; the word is always there, the colour only supports it. */
export function ColorBadge({ color, label }: { color: string; label: string }) {
  const known = (BADGE_COLORS as readonly string[]).includes(color) ? color : "gray";
  return <span className={`badge opt-${known}`}>{label}</span>;
}
