import { createContext, type ReactNode, useContext, useEffect, useId, useRef, useState } from "react";

const FOCUSABLE = 'button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [href], [tabindex]:not([tabindex="-1"])';

const SavedContext = createContext<() => void>(() => {});
/** For a form that saves and stays open: call it so what is now in the fields no longer counts as unsaved. */
export const useDialogSaved = () => useContext(SavedContext);

/** What the person can change in the dialog: field values and which toggle is pressed. */
const contentOf = (node: HTMLElement | null) =>
  JSON.stringify(
    [...(node?.querySelectorAll<HTMLElement>("input, select, textarea, [aria-pressed]") ?? [])].map(
      (el) => el.getAttribute("aria-pressed") ?? (el as HTMLInputElement).value,
    ),
  );

/**
 * Modal dialog: Esc closes, Tab stays inside, focus returns to the opener on close.
 * Esc and a click on the backdrop ask first when something was changed; the form's own cancel button does not.
 */
export default function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const titleId = useId();
  const box = useRef<HTMLDivElement>(null);
  const [asking, setAsking] = useState(false);
  const [saves, setSaves] = useState(0);
  const untouched = useRef("");
  const typingAt = useRef<HTMLElement | null>(null);
  useEffect(() => {
    untouched.current = contentOf(box.current);
  }, [saves]);

  function keepEditing() {
    setAsking(false);
    typingAt.current?.focus();
  }
  function dismiss() {
    if (asking) return keepEditing();
    if (contentOf(box.current) === untouched.current) return onClose();
    typingAt.current = document.activeElement as HTMLElement | null;
    setAsking(true);
  }
  const dismissRef = useRef(dismiss);
  dismissRef.current = dismiss;

  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    const node = box.current;
    (node?.querySelector<HTMLElement>("[data-autofocus]") ?? node?.querySelector<HTMLElement>(FOCUSABLE))?.focus();

    function onKey(e: KeyboardEvent) {
      if (e.key === "Escape") {
        e.stopPropagation();
        dismissRef.current();
        return;
      }
      if (e.key !== "Tab" || !node) return;
      const items = [...node.querySelectorAll<HTMLElement>(FOCUSABLE)];
      if (items.length === 0) return;
      const first = items[0];
      const last = items[items.length - 1];
      if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    }
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("keydown", onKey);
      opener?.focus?.();
    };
  }, []);

  return (
    <div
      className="scrim"
      onMouseDown={(e) => {
        if (e.target !== e.currentTarget) return;
        e.preventDefault(); // keep focus inside the dialog
        if (!asking) dismiss();
      }}
    >
      <div className="dialog" role="dialog" aria-modal="true" aria-labelledby={titleId} ref={box}>
        <h2 id={titleId}>{title}</h2>
        <SavedContext.Provider value={() => setSaves((n) => n + 1)}>{children}</SavedContext.Provider>
        {asking && (
          <div className="banner discard" role="alert">
            <span>Bỏ nội dung đang nhập?</span>
            <span className="form-actions">
              <button type="button" className="btn" autoFocus onClick={keepEditing}>
                Tiếp tục nhập
              </button>
              <button type="button" className="btn danger" onClick={onClose}>
                Bỏ nội dung
              </button>
            </span>
          </div>
        )}
      </div>
    </div>
  );
}
