import LinearProgress from "@mui/material/LinearProgress";

const COLORS = { income: "success", expense: "error", warn: "warning" } as const;

/** Decorative: the same numbers are always written next to it. */
export function ProgressBar({ percent, tone }: { percent: number; tone: keyof typeof COLORS }) {
  return <LinearProgress aria-hidden="true" className="track" variant="determinate" color={COLORS[tone]} value={Math.min(percent, 100)} />;
}
