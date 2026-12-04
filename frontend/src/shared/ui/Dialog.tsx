import Alert from "@mui/material/Alert";
import MuiDialog from "@mui/material/Dialog";
import DialogTitle from "@mui/material/DialogTitle";
import { createContext, type MouseEvent, type ReactNode, useCallback, useContext, useEffect, useId, useRef, useState } from "react";
import { Button } from "./Button";

const FOCUSABLE = 'button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [href], [tabindex]:not([tabindex="-1"])';

const SavedContext = createContext<() => void>(() => {});
/** For a form that saves and stays open: call it so what is now in the fields no longer counts as unsaved. */
export const useDialogSaved = () => useContext(SavedContext);

/** What the person can change in the dialog: field values and which toggle is pressed. */
const contentOf = (node: HTMLElement | null) =>
  JSON.stringify(
    [...(node?.querySelectorAll<HTMLElement>("input, select, textarea, [aria-pressed]") ?? [])].map(
      (el) => {
        const input = el as HTMLInputElement;
        if (input.type === "checkbox" || input.type === "radio") return String(input.checked);
        return el.getAttribute("aria-pressed") ?? input.value;
      },
    ),
  );

/**
 * Modal dialog on top of MUI's (which keeps Tab inside). Focus starts on `data-autofocus` and returns to the opener.
 * Esc and a click on the backdrop ask first when something was changed; the form's own cancel button does not.
 */
export function Dialog({
  title,
  onClose,
  unsaved,
  children,
}: {
  title: string;
  onClose: () => void;
  /** For a dialog whose controls save by themselves: says whether closing would lose anything. */
  unsaved?: (box: HTMLElement) => boolean;
  children: ReactNode;
}) {
  const titleId = useId();
  const box = useRef<HTMLDivElement | null>(null);
  const [asking, setAsking] = useState(false);
  const [saves, setSaves] = useState(0);
  const untouched = useRef("");
  const typingAt = useRef<HTMLElement | null>(null);
  // Read while rendering, before anything inside the dialog takes the focus.
  const [opener] = useState(() => document.activeElement as HTMLElement | null);

  // MUI mounts the content through a portal, so work that needs the fields runs when they appear.
  const attach = useCallback((node: HTMLDivElement | null) => {
    box.current = node;
    if (!node) return;
    untouched.current = contentOf(node);
    if (node.contains(document.activeElement)) {
      if (!node.querySelector("[data-autofocus]")) return;
    }
    (node.querySelector<HTMLElement>("[data-autofocus]") ?? node.querySelector<HTMLElement>(FOCUSABLE))?.focus();
  }, []);

  useEffect(() => {
    if (saves > 0) untouched.current = contentOf(box.current);
  }, [saves]);

  useEffect(() => () => opener?.focus?.(), [opener]);

  function keepEditing() {
    setAsking(false);
    typingAt.current?.focus();
  }

  function dismiss(reason: "backdropClick" | "escapeKeyDown") {
    if (asking) {
      if (reason === "escapeKeyDown") keepEditing();
      return;
    }
    const changed = unsaved ? !!box.current && unsaved(box.current) : contentOf(box.current) !== untouched.current;
    if (!changed) return onClose();
    typingAt.current = document.activeElement as HTMLElement | null;
    setAsking(true);
  }

  return (
    <MuiDialog
      open
      onClose={(_e, reason) => dismiss(reason)}
      aria-labelledby={titleId}
      transitionDuration={0}
      disableRestoreFocus
      slotProps={{
        // Pressing the backdrop must not take the focus out of the field being typed in.
        root: {
          onMouseDown: (e: MouseEvent) => {
            if (!box.current?.contains(e.target as Node)) e.preventDefault();
          },
        },
      }}
    >
      <div ref={attach}>
        <DialogTitle id={titleId} className="dialog-title">
          {title}
        </DialogTitle>
        <SavedContext.Provider value={() => setSaves((n) => n + 1)}>{children}</SavedContext.Provider>
        {asking && (
          <Alert severity="error" variant="outlined" icon={false} className="discard">
            <span>Bỏ nội dung đang nhập?</span>
            <span className="discard-actions">
              <Button autoFocus onClick={keepEditing}>
                Tiếp tục nhập
              </Button>
              <Button variant="danger" onClick={onClose}>
                Bỏ nội dung
              </Button>
            </span>
          </Alert>
        )}
      </div>
    </MuiDialog>
  );
}
