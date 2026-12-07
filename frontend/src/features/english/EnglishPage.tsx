import { useEffect, useState } from "react";
import { errorMessage } from "../../shared/api";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, EmptyState, ErrorBanner, FormError, PageHeader, Skeleton, TextField } from "../../shared/ui";
import { type LessonRef, type Note, listNotes, MAX_NOTE, rescheduleNotes, retryNote, submitNote } from "./api";
import { LessonDialog } from "./components/LessonDialog";
import { VocabSection } from "./components/VocabSection";
import "./english.css";

const STATUS_TEXT: Record<Note["status"], (n: Note) => string> = {
  processing: () => "Đang xử lý, bài ôn sẽ hiện ở đây…",
  done: (n) => `Đã có ${n.lessons.length} bài ôn`,
  failed: () => "Chưa sinh được đủ bài ôn",
  empty: () => "Không tìm thấy lỗi nào để ôn",
};

const sessionText = (l: LessonRef) =>
  l.sessionAt === null
    ? "chưa xếp lịch"
    : `${l.scheduled ? "buổi ôn" : "chưa xếp lịch đủ, buổi ôn"} ${new Date(l.sessionAt).toLocaleString("vi-VN", {
        timeZone: "Asia/Ho_Chi_Minh",
        hour: "2-digit",
        minute: "2-digit",
        day: "2-digit",
        month: "2-digit",
      })}`;

const when = (iso: string) => new Date(iso).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" });

/** `dataVersion` goes up when data was changed from outside the page; `pollMs` is how often a note being processed is asked about. */
export function EnglishPage({ dataVersion = 0, pollMs = 3000 }: { dataVersion?: number; pollMs?: number } = {}) {
  const { data: notes, loadError, reload, loading } = useResource(listNotes);
  useOnBump(dataVersion, () => void reload());
  const [text, setText] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();
  const [opened, setOpened] = useState<string | undefined>(
    () => new URLSearchParams(window.location.search).get("lesson") ?? undefined,
  );
  const [rescheduling, setRescheduling] = useState(false);

  const working = (notes ?? []).some((n) => n.status === "processing");
  useEffect(() => {
    if (!working) return;
    const timer = setInterval(() => void reload(), pollMs);
    return () => clearInterval(timer);
  }, [working, pollMs, reload]);

  async function send() {
    setSending(true);
    setError(undefined);
    try {
      await submitNote(text);
      setText("");
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSending(false);
    }
  }

  async function retry(id: string) {
    setError(undefined);
    try {
      await retryNote(id);
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const unscheduled = (notes ?? []).some((n) => n.lessons.some((l) => l.status === "ready" && !l.scheduled));

  async function reschedule() {
    setRescheduling(true);
    setError(undefined);
    try {
      await rescheduleNotes();
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setRescheduling(false);
    }
  }

  return (
    <section className="english" aria-busy={loading}>
      <PageHeader title="Học tiếng Anh" />
      <Card>
        <form
          className="english-form"
          onSubmit={(e) => {
            e.preventDefault();
            void send();
          }}
        >
          <TextField
            label="Các lỗi cần ôn"
            hint={`Gõ tự do, ví dụ: hôm nay mình sai "I have went to school". Tối đa ${MAX_NOTE} ký tự.`}
            rows={5}
            value={text}
            onValueChange={setText}
          />
          <FormError message={error} />
          <div className="english-actions">
            <Button type="submit" variant="primary" disabled={sending || text.trim() === ""}>
              {sending ? "Đang gửi…" : "Gửi"}
            </Button>
          </div>
        </form>
      </Card>

      {unscheduled && (
        <p className="english-unscheduled" role="status">
          Một số bài ôn chưa có task hoặc buổi ôn trên Lịch.
          <Button variant="ghost" disabled={rescheduling} onClick={() => void reschedule()}>
            {rescheduling ? "Đang xếp…" : "Xếp lịch lại"}
          </Button>
        </p>
      )}
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được các ghi chú, hãy thử lại.</ErrorBanner>}
      {notes === null ? (
        !loadError && <Skeleton />
      ) : notes.length === 0 ? (
        <EmptyState message="Chưa có ghi chú nào. Gõ các lỗi tiếng Anh bạn vừa mắc để có bài ôn." />
      ) : (
        <ul aria-label="Ghi chú đã gửi" className="english-notes">
          {notes.map((n) => (
            <li key={n.id}>
              <Card>
                <p className="english-when">{when(n.createdAt)}</p>
                <p className="english-text">{n.text}</p>
                <p className="english-status" data-status={n.status}>
                  {STATUS_TEXT[n.status](n)}
                  {n.status === "failed" && (
                    <Button variant="ghost" onClick={() => void retry(n.id)}>
                      Thử lại
                    </Button>
                  )}
                </p>
                {n.lessons.length > 0 && (
                  <ul className="english-lessons" aria-label="Bài ôn">
                    {n.lessons.map((l) => (
                      <li key={l.id}>
                        {l.status === "ready" ? (
                          <Button variant="ghost" onClick={() => setOpened(l.id)}>
                            {l.topic}
                          </Button>
                        ) : (
                          <span>{l.topic} (chưa có nội dung)</span>
                        )}
                        {l.status === "ready" && (
                          <span className="english-session">
                            {" "}
                            · {sessionText(l)}
                            {l.passed ? ` · đã đạt ${l.bestScore}/10` : l.bestScore !== null ? ` · cao nhất ${l.bestScore}/10` : ""}
                          </span>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </Card>
            </li>
          ))}
        </ul>
      )}

      <VocabSection pollMs={pollMs} />

      {opened && <LessonDialog id={opened} onClose={() => setOpened(undefined)} onMarked={() => void reload()} pollMs={pollMs} />}
    </section>
  );
}
