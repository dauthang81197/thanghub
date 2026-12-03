import Paper, { type PaperProps } from "@mui/material/Paper";
import type { ElementType } from "react";

export function Card({ className, ...props }: PaperProps & { component?: ElementType; "aria-label"?: string }) {
  return <Paper variant="outlined" className={["card", className].filter(Boolean).join(" ")} {...props} />;
}
