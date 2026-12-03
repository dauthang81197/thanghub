import MuiSkeleton from "@mui/material/Skeleton";

/** Placeholder that keeps the room of what is loading. */
export function Skeleton({ height = 80, className }: { height?: number; className?: string }) {
  return <MuiSkeleton variant="rounded" height={height} aria-hidden="true" className={["skel", className].filter(Boolean).join(" ")} />;
}
