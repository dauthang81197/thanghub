import { createContext, type FormEvent, type ReactNode, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { jsonInit, requestVoid } from "../api";
import { useSubmit } from "../hooks/useSubmit";
import { Dialog, FormActions, TextField } from "../ui";

/** What stands where a covered figure would be. */
export const MASK = "••••••";
export const IDLE_MS = 5 * 60 * 1000;

export type Privacy = {
  /** Figures that give the salary away must not be on the page. */
  covered: boolean;
  /** Asks for the code if needed; false when the person gave up. */
  reveal: () => Promise<boolean>;
  cover: () => void;
};

// Without a provider nothing is covered; the app puts one around everything signed in.
const PrivacyContext = createContext<Privacy>({ covered: false, reveal: async () => true, cover: () => {} });
export const usePrivacy = () => useContext(PrivacyContext);

/** Covered until the code is given, and again when `scope` changes, the app is left, or nothing happens for a while. */
export function PrivacyProvider({ scope, children }: { scope: string; children: ReactNode }) {
  const [revealed, setRevealed] = useState(false);
  const [asking, setAsking] = useState(false);
  const waiting = useRef<((ok: boolean) => void)[]>([]);

  const settle = useCallback((ok: boolean) => {
    setRevealed(ok);
    setAsking(false);
    waiting.current.splice(0).forEach((answer) => answer(ok));
  }, []);
  const cover = useCallback(() => settle(false), [settle]);
  const reveal = useCallback(() => {
    if (revealed) return Promise.resolve(true);
    setAsking(true);
    return new Promise<boolean>((answer) => waiting.current.push(answer));
  }, [revealed]);

  // Covered in the same render that shows the other screen, so no figure appears there for a moment.
  const [seen, setSeen] = useState(scope);
  if (seen !== scope) {
    setSeen(scope);
    setRevealed(false);
  }
  useEffect(() => cover(), [scope, cover]);

  // Also while the code is being asked for: leaving then must not end with the figures open.
  const watching = revealed || asking;
  useEffect(() => {
    if (!watching) return;
    // A file or camera chooser takes the focus, or hides the app, while the person is still using it.
    let choosing = false;
    let timer = setTimeout(cover, IDLE_MS);
    const active = () => {
      choosing = false;
      clearTimeout(timer);
      timer = setTimeout(cover, IDLE_MS);
    };
    const click = (e: Event) => {
      if (e.target instanceof HTMLInputElement && e.target.type === "file") choosing = true;
    };
    const left = () => {
      if (!choosing) cover();
    };
    const visibility = () => {
      if (document.visibilityState === "hidden") left();
      else choosing = false; // back from a camera, which may not give the window its focus event
    };
    const chosen = (e: Event) => {
      if (e.target instanceof HTMLInputElement && e.target.type === "file") choosing = false;
    };
    const back = () => {
      choosing = false;
    };
    const used = ["pointerdown", "keydown", "wheel", "touchmove"];
    used.forEach((name) => document.addEventListener(name, active, true));
    document.addEventListener("click", click, true);
    document.addEventListener("change", chosen, true);
    document.addEventListener("cancel", chosen, true);
    document.addEventListener("visibilitychange", visibility);
    window.addEventListener("blur", left);
    window.addEventListener("focus", back);
    return () => {
      clearTimeout(timer);
      used.forEach((name) => document.removeEventListener(name, active, true));
      document.removeEventListener("click", click, true);
      document.removeEventListener("change", chosen, true);
      document.removeEventListener("cancel", chosen, true);
      document.removeEventListener("visibilitychange", visibility);
      window.removeEventListener("blur", left);
      window.removeEventListener("focus", back);
    };
  }, [watching, cover]);

  const value = useMemo(() => ({ covered: !revealed, reveal, cover }), [revealed, reveal, cover]);
  return (
    <PrivacyContext.Provider value={value}>
      {children}
      {asking && <PinDialog onOpened={() => settle(true)} onClose={() => settle(false)} />}
    </PrivacyContext.Provider>
  );
}

function PinDialog({ onOpened, onClose }: { onOpened: () => void; onClose: () => void }) {
  const [pin, setPin] = useState("");
  const form = useSubmit("Không kiểm tra được mã, hãy thử lại.");
  // The answer to a dialog that has since been closed opens nothing.
  const there = useRef(true);
  useEffect(() => {
    there.current = true;
    return () => void (there.current = false);
  }, []);

  function submit(e: FormEvent) {
    e.preventDefault();
    void form.run(async () => {
      await requestVoid("/api/v1/privacy/unlock", jsonInit("POST", { pin }));
      if (there.current) onOpened();
    });
  }

  return (
    <Dialog title="Nhập mã PIN" onClose={onClose} unsaved={() => false}>
      <form onSubmit={submit} aria-label="Nhập mã PIN">
        <TextField
          label="Mã PIN"
          type="password"
          inputMode="numeric"
          autoComplete="one-time-code"
          autoFocusInDialog
          value={pin}
          onValueChange={setPin}
          error={form.error?.message}
        />
        <FormActions onCancel={onClose} submitLabel="Mở" sending={form.sending} />
      </form>
    </Dialog>
  );
}
