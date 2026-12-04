import { useEffect, useRef, useState } from "react";
import { Button, CloseIcon, ErrorBanner } from "../../../../shared/ui";
import type { Entry } from "../../api";
import { ChatImage } from "./ChatImage";
import { Composer, dataUrl, type Pending } from "./Composer";
import { EntryCard } from "./EntryCard";
import { useChat } from "./useChat";

export type ChatPanelProps = {
  open: boolean;
  /** The entry last saved through the page's edit dialog, so its card follows. */
  edited: Entry | null;
  onClose: () => void;
  onEdit: (entry: Entry) => void;
  /** Entries were recorded or removed: the page behind should reload. */
  onChanged: () => void;
};

/** The conversation. It stays mounted while closed so a half-typed message or one on its way is not lost. */
export function ChatPanel({ open, edited, onClose, onEdit, onChanged }: ChatPanelProps) {
  const chat = useChat(open, edited);
  const [pending, setPending] = useState<Pending | null>(null);
  const log = useRef<HTMLDivElement>(null);
  const newest = chat.messages.at(-1)?.id;

  const panel = useRef<HTMLElement>(null);

  useEffect(() => {
    if (open) panel.current?.querySelector("textarea")?.focus();
  }, [open]);

  /** A photo that finishes loading pushes the newest message down; follow it unless the reader scrolled away. */
  function followPhoto() {
    const box = log.current;
    if (box && box.scrollHeight - box.scrollTop - box.clientHeight < 300) box.scrollTop = box.scrollHeight;
  }

  useEffect(() => {
    if (open && log.current) log.current.scrollTop = log.current.scrollHeight;
  }, [open, newest, pending]);

  return (
    <section
      ref={panel}
      className="chat-panel card"
      role="dialog"
      aria-label="Trợ lý ghi chi tiêu"
      hidden={!open}
      onKeyDown={(e) => e.key === "Escape" && onClose()}
    >
      <header className="chat-head">
        <strong>Trợ lý ghi chi tiêu</strong>
        <Button variant="ghost" aria-label="Đóng chat" onClick={onClose}>
          <CloseIcon fontSize="small" />
        </Button>
      </header>

      <div className="chat-log" ref={log} aria-live="polite" onLoadCapture={followPhoto}>
        {chat.loadError && <ErrorBanner onRetry={() => void chat.load()}>Không tải được lịch sử chat.</ErrorBanner>}
        {chat.hasMore && (
          <Button variant="ghost" onClick={() => void chat.load(chat.messages[0]?.id)}>
            Xem tin cũ hơn
          </Button>
        )}
        {chat.loaded && chat.messages.length === 0 && !pending && (
          <p className="chat-intro">
            Nhắn khoản vừa chi, ví dụ "ăn phở 45k", hoặc chụp bill. Mình ghi ngay, bạn sửa hoặc hoàn tác được. Nội
            dung gửi ở đây được chuyển tới Claude (Anthropic) để đọc.
          </p>
        )}
        {chat.messages.map((m) => (
          <div className="chat-turn" key={m.id}>
            {m.hasImage && <ChatImage id={m.id} />}
            {m.text && <p className="chat-bubble mine">{m.text}</p>}
            <p className="chat-bubble">{m.reply}</p>
            {m.entries.length > 0 && (
              <ul className="chat-cards">
                {m.entries.map((r) => (
                  <EntryCard
                    key={r.id}
                    recorded={r}
                    onEdit={onEdit}
                    onDeleted={(id) => {
                      chat.setEntry(id, null);
                      onChanged();
                    }}
                  />
                ))}
              </ul>
            )}
          </div>
        ))}
        {pending && (
          <div className="chat-turn">
            {pending.picture && <img className="chat-photo" src={dataUrl(pending.picture)} alt="Ảnh đang gửi" />}
            {pending.text && <p className="chat-bubble mine">{pending.text}</p>}
            <p className="chat-bubble" role="status">
              Đang đọc…
            </p>
          </div>
        )}
      </div>

      <Composer
        onPending={setPending}
        onSent={(message) => {
          chat.add(message);
          if (message.entries.length > 0) onChanged();
        }}
        // The answer may have been lost after the server recorded it.
        onFailed={() => {
          void chat.load();
          onChanged();
        }}
      />
    </section>
  );
}
