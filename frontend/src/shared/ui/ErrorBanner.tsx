import Alert from "@mui/material/Alert";
import type { ReactNode } from "react";
import { Button } from "./Button";

/** A failure the whole page or panel should know about, with a way to try again when there is one. */
export function ErrorBanner({ children, onRetry }: { children: ReactNode; onRetry?: () => void }) {
  return (
    <Alert severity="error" variant="outlined" className="banner" action={onRetry && <Button onClick={onRetry}>Thử lại</Button>}>
      {children}
    </Alert>
  );
}
