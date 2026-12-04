import { useRef } from "react";
import { Button, type ButtonProps } from "../../../shared/ui";

/** A button that opens the file chooser for one PDF. */
export function PdfButton({ label, busy, onFile, ...button }: { label: string; busy: boolean; onFile: (file: File) => void } & Omit<ButtonProps, "onClick">) {
  const input = useRef<HTMLInputElement>(null);
  return (
    <>
      <Button {...button} disabled={busy} onClick={() => input.current?.click()}>
        {busy ? "Đang tải lên…" : label}
      </Button>
      <input
        ref={input}
        type="file"
        accept="application/pdf,.pdf"
        hidden
        data-testid={`file ${button["aria-label"] ?? label}`}
        onChange={(ev) => {
          const file = ev.target.files?.[0];
          // Cleared so that choosing the same file again still counts.
          ev.target.value = "";
          if (file) onFile(file);
        }}
      />
    </>
  );
}
