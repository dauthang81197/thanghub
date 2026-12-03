import Portal from "@mui/material/Portal";
import { useEffect, useRef } from "react";

/** A short confirmation that leaves by itself. Rendered on the body so an open dialog does not silence it. */
export function Toast({ message, onDone, duration = 4000 }: { message: string; onDone: () => void; duration?: number }) {
  const done = useRef(onDone);
  done.current = onDone;
  useEffect(() => {
    const timer = setTimeout(() => done.current(), duration);
    return () => clearTimeout(timer);
  }, [message, duration]);

  return (
    <Portal>
      <div className="toast" role="status">
        {message}
      </div>
    </Portal>
  );
}
