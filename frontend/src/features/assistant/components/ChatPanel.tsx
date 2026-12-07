import { useEffect, useRef, useState } from "react";
import { usePrivacy } from "../../../shared/privacy";
import { Button, CloseIcon, ErrorBanner } from "../../../shared/ui";
import { ChangeCard } from "./ChangeCard";
import { ChatImage } from "./ChatImage";
import { Composer, dataUrl, type Pending } from "./Composer";
import { useChat } from "./useChat";

export type ChatPanelProps = {
  open: boolean;
  onClose: () => void;
  /** Data may have changed: the page behind should reload. */
  onChanged: () => void;
  /** A question to put in the box, to be changed or sent. */
  ask?: { id: number; text: string };
};

/** The conversation. It stays mounted while closed so a half-typed message or one on its way is not lost. */
export function ChatPanel({ open, onClose, onChanged, ask }: ChatPanelProps) {
  const chat = useChat(open);
  // Covered, the conversation is taken off the page; what is half typed stays.
  const { covered } = usePrivacy();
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
      aria-label="Trợ lý ThangHub"
      hidden={!open}
      onKeyDown={(e) => e.key === "Escape" && onClose()}
    >
      <header className="chat-head">
        <strong>Trợ lý ThangHub</strong>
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
            Ghi, sửa, xóa hay hỏi về chi tiêu, task, lịch và sách, ví dụ "ăn phở 45k", "mai nộp báo cáo", "mai 9h họp,
            nhắc trước 30 phút", "đọc xong Dune", hoặc chụp bill. Mọi thay đổi chờ bạn xác nhận. Nội dung gửi ở đây và dữ liệu liên quan được chuyển
            tới Claude (Anthropic) để xử lý.
          </p>
        )}
        {!covered && chat.messages.map((m) => (
          <div className="chat-turn" key={m.id}>
            {m.hasImage && <ChatImage id={m.id} />}
            {m.text && <p className="chat-bubble mine">{m.text}</p>}
            <p className="chat-bubble">{m.reply}</p>
            {m.changes.length > 0 && (
              <ChangeCard
                message={m}
                onSettled={(settled) => {
                  chat.add(settled);
                  if (settled.status === "done") onChanged();
                }}
                onUnknown={() => {
                  void chat.load();
                  onChanged();
                }}
              />
            )}
          </div>
        ))}
        {!covered && pending && (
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
        draft={ask}
        onPending={setPending}
        onSent={chat.add}
        // The answer may have been lost after the server stored it.
        onFailed={() => void chat.load()}
      />
    </section>
  );
}
