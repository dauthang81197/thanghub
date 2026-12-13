import { type FormEvent, type ReactNode, useCallback, useRef, useState } from "react";
import { errorMessage } from "../../shared/api";
import { useResource } from "../../shared/hooks/useResource";
import { Button, ErrorBanner, Skeleton } from "../../shared/ui";
import { connectDrive, getLesson, getPart, type Marked, type Part, submitAnswers } from "./api";

/**
 * One part over the whole screen: the video on the left (it can be folded away), the exercise on the right, the other
 * parts of its lesson and "Gửi bài" at the bottom. Answers are marked by the server and shown beside each blank.
 */
export function PartPlayer({ partId, onOpen, onExit }: { partId: string; onOpen: (id: string) => void; onExit: (courseId: string) => void }) {
  const load = useCallback(() => getPart(partId), [partId]);
  const { data: part, loadError, reload } = useResource(load);
  const loadLesson = useCallback(() => (part ? getLesson(part.lessonId) : Promise.resolve(null)), [part]);
  const { data: lesson } = useResource(loadLesson);
  const [folded, setFolded] = useState(false);

  return (
    <div className="player" role="region" aria-label={part?.title ?? "Part"}>
      <header className="player-head">
        <Button onClick={() => part && onExit(part.courseId)} disabled={!part}>
          ✕ Thoát
        </Button>
        <h1>{part ? (lesson ? `${lesson.lesson.title} · ${part.title}` : part.title) : ""}</h1>
        <span />
      </header>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được part.</ErrorBanner>}
      {!part && !loadError && <Skeleton height={320} />}
      {part && (
        <Exercise
          key={part.id}
          part={part}
          folded={folded}
          onFold={() => setFolded((f) => !f)}
          footer={
            lesson && lesson.lesson.parts.length > 1 ? (
              <label className="player-pick">
                <span>Các part của bài</span>
                <select value={part.id} onChange={(e) => onOpen(e.target.value)}>
                  {lesson.lesson.parts.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.position}. {p.title}
                    </option>
                  ))}
                </select>
              </label>
            ) : (
              <span />
            )
          }
        />
      )}
    </div>
  );
}

/** The owner connects Google Drive once; after that every Drive video plays here without a Google sign-in. */
function DriveConnect({ leave = (url: string) => window.location.assign(url) }: { leave?: (url: string) => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();

  async function connect() {
    setBusy(true);
    setError(undefined);
    try {
      leave((await connectDrive(window.location.pathname + window.location.search)).url);
    } catch (e) {
      setError(errorMessage(e, "Không kết nối được Google Drive, hãy thử lại."));
      setBusy(false);
    }
  }

  return (
    <div className="player-connect">
      <p>Video của part này nằm trên Google Drive. Kết nối Google Drive một lần để xem, các lần sau không cần đăng nhập lại.</p>
      <Button variant="primary" onClick={() => void connect()} disabled={busy}>
        Kết nối Google Drive
      </Button>
      {error && <p role="alert">{error}</p>}
    </div>
  );
}

function Exercise({ part, folded, onFold, footer }: { part: Part; folded: boolean; onFold: () => void; footer: ReactNode }) {
  const video = useRef<HTMLVideoElement>(null);
  const hasVideo = !!(part.driveEmbedUrl || part.videoUrl);
  const [answers, setAnswers] = useState<string[]>(() => Array(part.blanks).fill(""));
  const [marked, setMarked] = useState<Marked>();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();

  const [videoProblem, setVideoProblem] = useState<string>();

  /** The player only says "error"; ask the stream why, so the owner knows what to fix. */
  async function explain(streamUrl: string) {
    let status = 0;
    let why = "";
    try {
      const res = await fetch(streamUrl, { headers: { Range: "bytes=0-0" } });
      status = res.status;
      if (status !== 200 && status !== 206) why = (await res.text()).slice(0, 80);
    } catch {
      // no answer at all
    }
    const detail = why ? ` (Mã lỗi: ${why})` : status === 0 ? " (Mã lỗi: không kết nối được máy chủ)" : "";
    setVideoProblem(
      (status === 403
        ? "Google Drive không cho đọc file này. Kiểm tra tài khoản đã kết nối có quyền xem file, hoặc kết nối lại Google Drive."
        : status === 404
          ? "Không tìm thấy file trên Google Drive, kiểm tra lại link video."
          : status === 200 || status === 206
            ? "Trình duyệt không phát được định dạng video này. Hãy dùng file mp4 (H.264) hoặc webm."
            : "Không tải được video từ Google Drive lúc này, hãy thử lại sau.") + (status === 200 || status === 206 ? "" : detail),
    );
  }

  const skip = (seconds: number) => {
    const v = video.current;
    if (v) v.currentTime = Math.max(0, Math.min(v.duration || Infinity, v.currentTime + seconds));
  };

  async function submit(e: FormEvent) {
    e.preventDefault();
    setSending(true);
    setError(undefined);
    try {
      setMarked(await submitAnswers(part.id, answers));
    } catch (err) {
      setError(errorMessage(err, "Không gửi được bài, hãy thử lại."));
    } finally {
      setSending(false);
    }
  }

  function again() {
    setMarked(undefined);
    setAnswers(Array(part.blanks).fill(""));
  }

  const result = (blank: number) => marked?.results.find((r) => r.blank === blank);

  return (
    <form className={`player-body${folded ? " is-folded" : ""}`} onSubmit={submit}>
      <section className="player-media" aria-label={hasVideo || !part.pdfEmbedUrl ? "Video" : "Tài liệu"}>
        <div className="player-media-bar">
          <Button variant="ghost" onClick={onFold} aria-expanded={!folded}>
            {folded ? (hasVideo || !part.pdfEmbedUrl ? "Mở video ›" : "Mở tài liệu ›") : "‹ Thu gọn"}
          </Button>
        </div>
        {!folded && (
          <>
            {part.driveConnect ? (
              <DriveConnect />
            ) : part.driveEmbedUrl && !part.driveStreamUrl ? (
              <iframe className="player-video" title="Video" src={part.driveEmbedUrl} allow="autoplay; fullscreen" allowFullScreen />
            ) : part.driveStreamUrl || part.videoUrl ? (
              <>
                <video
                  ref={video}
                  className="player-video"
                  src={part.driveStreamUrl ?? part.videoUrl ?? undefined}
                  controls
                  preload="metadata"
                  onError={() => part.driveStreamUrl && void explain(part.driveStreamUrl)}
                />
                {videoProblem && (
                  <p role="alert" className="player-problem">
                    {videoProblem}
                  </p>
                )}
                <div className="player-skip">
                  <Button variant="ghost" onClick={() => skip(-10)} aria-label="Lùi 10 giây">
                    ⟲ 10s
                  </Button>
                  <Button variant="ghost" onClick={() => skip(10)} aria-label="Tới 10 giây">
                    10s ⟳
                  </Button>
                </div>
              </>
            ) : (
              !part.pdfEmbedUrl && <p className="muted">Part này chưa có video.</p>
            )}
            {part.pdfEmbedUrl && !part.driveConnect && (
              <>
                <iframe className="player-pdf" title="Tài liệu PDF" src={part.pdfStreamUrl ?? part.pdfEmbedUrl} />
                {part.pdfUrl && (
                  <a className="player-pdf-open" href={part.pdfUrl} target="_blank" rel="noopener noreferrer">
                    Mở PDF trên Google Drive
                  </a>
                )}
              </>
            )}
          </>
        )}
      </section>
      <section className="player-exercise" aria-label="Bài tập">
        {part.exerciseTitle && <p className="player-instruction">{part.exerciseTitle}</p>}
        {part.blanks === 0 && part.parts.length === 0 && <p className="muted">Part này chưa có bài tập.</p>}
        <div className="gap-text">
          {part.parts.map((p, i) =>
            p.blank === null ? (
              <span key={i}>{p.text}</span>
            ) : (
              <span key={i} className={`gap${result(p.blank) ? (result(p.blank)!.correct ? " is-right" : " is-wrong") : ""}`}>
                <span className="gap-no" aria-hidden="true">
                  {p.blank}
                </span>
                <input
                  aria-label={`Chỗ trống ${p.blank}`}
                  value={answers[p.blank - 1] ?? ""}
                  readOnly={!!marked}
                  autoComplete="off"
                  spellCheck={false}
                  onChange={(e) => setAnswers((a) => a.map((v, n) => (n === p.blank! - 1 ? e.target.value : v)))}
                />
                {result(p.blank) && (
                  <span className="gap-mark">{result(p.blank)!.correct ? "Đúng" : `Sai · đáp án: ${result(p.blank)!.answers.join(" / ")}`}</span>
                )}
              </span>
            ),
          )}
        </div>
        {marked && (
          <p className="player-score" role="status">
            Bạn đúng {marked.score}/{marked.total} chỗ trống. {cupsMessage(marked)}
          </p>
        )}
        {error && <ErrorBanner>{error}</ErrorBanner>}
      </section>
      <footer className="player-foot">
        {footer}
        {part.blanks > 0 &&
          (marked ? (
            <Button variant="primary" onClick={again}>
              Làm lại
            </Button>
          ) : (
            <Button variant="primary" type="submit" disabled={sending}>
              Gửi bài →
            </Button>
          ))}
      </footer>
    </form>
  );
}

/** What the hand-in earned; a worse one keeps what the part already has. */
export function cupsMessage(m: Pick<Marked, "bestCups" | "improved">) {
  if (m.improved) return `Bạn nhận được ${m.bestCups} cúp.`;
  if (m.bestCups > 0) return `Bài này vẫn giữ ${m.bestCups} cúp.`;
  return "Chưa đủ 50% để nhận cúp, hãy làm lại.";
}
