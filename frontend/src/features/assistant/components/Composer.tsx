import { type ChangeEvent, type FormEvent, type KeyboardEvent, useEffect, useRef, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { Button, CameraIcon, CloseIcon, FormError, ImageIcon, SendIcon } from "../../../shared/ui";
import { type ChatMessage, type Picture, sendMessage } from "../api";
import { resizeImage } from "./resizeImage";

const ACCEPT = "image/jpeg,image/png,image/webp";

export type Pending = { text: string; picture: Picture | null };

export const dataUrl = (p: Picture) => `data:${p.type};base64,${p.data}`;

/**
 * What is being typed and the picture attached. Both leave the composer as soon as they are sent. A failed
 * message comes back, with the same id, so sending it again cannot record it twice if the first try did reach
 * the server.
 */
export function Composer({
  onPending,
  onSent,
  onFailed,
  draft,
}: {
  onPending: (pending: Pending | null) => void;
  onSent: (message: ChatMessage) => void;
  onFailed: () => void;
  draft?: { id: number; text: string };
}) {
  const [text, setText] = useState("");
  const [picture, setPicture] = useState<Picture | null>(null);
  const [error, setError] = useState<string>();
  const [sending, setSending] = useState(false);
  const [preparing, setPreparing] = useState(false);
  const inFlight = useRef(false); // state alone is too late for two key presses in one frame
  const id = useRef<string | null>(null);
  const camera = useRef<HTMLInputElement>(null);
  const gallery = useRef<HTMLInputElement>(null);
  const blocked = preparing || (!text.trim() && !picture);

  function changed() {
    id.current = null; // different content is a different message
    setError(undefined);
  }

  const box = useRef<HTMLTextAreaElement>(null);
  useEffect(() => {
    if (!draft || inFlight.current) return; // a message on its way may still come back to the box
    changed();
    setText(draft.text);
    box.current?.focus();
  }, [draft]);

  async function attach(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = ""; // choosing the same file again must fire again
    if (!file) return;
    changed();
    setPreparing(true);
    try {
      const ready = await resizeImage(file);
      changed();
      setPicture(ready);
    } catch {
      setError("Không đọc được ảnh này, hãy chọn ảnh JPEG, PNG hoặc WebP.");
    } finally {
      setPreparing(false);
    }
  }

  async function submit(e?: FormEvent) {
    e?.preventDefault();
    if (blocked || inFlight.current) return;
    inFlight.current = true;
    setSending(true);
    setError(undefined);
    id.current ??= crypto.randomUUID();
    const message = { id: id.current, text: text.trim(), picture };
    onPending(message);
    setText("");
    setPicture(null);
    try {
      const sent = await sendMessage(message);
      id.current = null;
      onSent(sent);
    } catch (err) {
      setText(text);
      setPicture(picture);
      setError(errorMessage(err, "Không gửi được, hãy thử lại."));
      onFailed();
    } finally {
      inFlight.current = false;
      setSending(false);
      onPending(null);
    }
  }

  function onKeyDown(e: KeyboardEvent) {
    // While a Vietnamese input method is composing, Enter belongs to it.
    if (e.key !== "Enter" || e.shiftKey || e.nativeEvent.isComposing) return;
    e.preventDefault();
    void submit();
  }

  return (
    <form className="chat-composer" onSubmit={submit} aria-label="Gửi cho trợ lý">
      <FormError message={error} />
      {picture && (
        <div className="chat-attached">
          <img src={dataUrl(picture)} alt="Ảnh sắp gửi" />
          <Button
            variant="ghost"
            aria-label="Bỏ ảnh"
            disabled={sending}
            onClick={() => {
              changed();
              setPicture(null);
            }}
          >
            <CloseIcon fontSize="small" />
          </Button>
        </div>
      )}
      <div className="chat-inputs">
        <input ref={camera} type="file" accept={ACCEPT} capture="environment" hidden data-testid="chat-camera" onChange={attach} />
        <input ref={gallery} type="file" accept={ACCEPT} hidden data-testid="chat-gallery" onChange={attach} />
        <Button variant="ghost" aria-label="Chụp bill" disabled={sending} onClick={() => camera.current?.click()}>
          <CameraIcon fontSize="small" />
        </Button>
        <Button variant="ghost" aria-label="Chọn ảnh" disabled={sending} onClick={() => gallery.current?.click()}>
          <ImageIcon fontSize="small" />
        </Button>
        <textarea
          ref={box}
          aria-label="Tin nhắn"
          placeholder="ăn phở 45k"
          rows={1}
          maxLength={2000}
          value={text}
          readOnly={sending}
          autoFocus
          onChange={(e) => {
            changed();
            setText(e.target.value);
          }}
          onKeyDown={onKeyDown}
        />
        <Button variant="ghost" type="submit" aria-label="Gửi" disabled={blocked || sending}>
          <SendIcon fontSize="small" />
        </Button>
      </div>
    </form>
  );
}
