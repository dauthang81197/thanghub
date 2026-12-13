import { type FormEvent, type ReactNode, useCallback, useRef, useState } from "react";
import { errorMessage } from "../../shared/api";
import { useResource } from "../../shared/hooks/useResource";
import { Button, ErrorBanner, Skeleton } from "../../shared/ui";
import { getCourse, getLesson, type Lesson, type Marked, submitAnswers } from "./api";
import { lessonNumber } from "./CourseLessonsPage";

/**
 * One lesson over the whole screen: the video on the left (it can be folded away), the exercise on the right,
 * the other lessons and "Gửi bài" at the bottom. Answers are marked by the server and shown beside each blank.
 */
export function LessonPlayer({ lessonId, onOpen, onExit }: { lessonId: string; onOpen: (id: string) => void; onExit: () => void }) {
  const load = useCallback(() => getLesson(lessonId), [lessonId]);
  const { data: lesson, loadError, reload } = useResource(load);
  const loadCourse = useCallback(() => (lesson ? getCourse(lesson.courseId) : Promise.resolve(null)), [lesson]);
  const { data: course } = useResource(loadCourse);
  const [folded, setFolded] = useState(false);

  return (
    <div className="player" role="region" aria-label={lesson?.title ?? "Bài học"}>
      <header className="player-head">
        <Button onClick={onExit}>✕ Thoát</Button>
        <h1>{lesson ? `${lessonNumber(lesson.position)}. ${lesson.title}` : ""}</h1>
        <span />
      </header>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được bài học.</ErrorBanner>}
      {!lesson && !loadError && <Skeleton height={320} />}
      {lesson && (
        <Exercise
          key={lesson.id}
          lesson={lesson}
          folded={folded}
          onFold={() => setFolded((f) => !f)}
          footer={
            course && course.lessons.length > 1 ? (
              <label className="player-pick">
                <span>Danh sách bài học</span>
                <select value={lesson.id} onChange={(e) => onOpen(e.target.value)}>
                  {course.lessons.map((l) => (
                    <option key={l.id} value={l.id}>
                      {lessonNumber(l.position)}. {l.title}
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

function Exercise({ lesson, folded, onFold, footer }: { lesson: Lesson; folded: boolean; onFold: () => void; footer: ReactNode }) {
  const video = useRef<HTMLVideoElement>(null);
  const [answers, setAnswers] = useState<string[]>(() => Array(lesson.blanks).fill(""));
  const [marked, setMarked] = useState<Marked>();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();

  const skip = (seconds: number) => {
    const v = video.current;
    if (v) v.currentTime = Math.max(0, Math.min(v.duration || Infinity, v.currentTime + seconds));
  };

  async function submit(e: FormEvent) {
    e.preventDefault();
    setSending(true);
    setError(undefined);
    try {
      setMarked(await submitAnswers(lesson.id, answers));
    } catch (err) {
      setError(errorMessage(err, "Không gửi được bài, hãy thử lại."));
    } finally {
      setSending(false);
    }
  }

  function again() {
    setMarked(undefined);
    setAnswers(Array(lesson.blanks).fill(""));
  }

  const result = (blank: number) => marked?.results.find((r) => r.blank === blank);

  return (
    <form className={`player-body${folded ? " is-folded" : ""}`} onSubmit={submit}>
      <section className="player-media" aria-label="Video">
        <div className="player-media-bar">
          <Button variant="ghost" onClick={onFold} aria-expanded={!folded}>
            {folded ? "Mở video ›" : "‹ Thu gọn"}
          </Button>
        </div>
        {!folded &&
          (lesson.videoUrl ? (
            <>
              <video ref={video} className="player-video" src={lesson.videoUrl} controls preload="metadata" />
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
            <p className="muted">Bài này chưa có video.</p>
          ))}
      </section>
      <section className="player-exercise" aria-label="Bài tập">
        {lesson.exerciseTitle && <p className="player-instruction">{lesson.exerciseTitle}</p>}
        {lesson.blanks === 0 && lesson.parts.length === 0 && <p className="muted">Bài này chưa có bài tập.</p>}
        <div className="gap-text">
          {lesson.parts.map((p, i) =>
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
        {lesson.blanks > 0 &&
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

/** What the hand-in earned; a worse one keeps what the lesson already has. */
export function cupsMessage(m: Pick<Marked, "bestCups" | "improved">) {
  if (m.improved) return `Bạn nhận được ${m.bestCups} cúp.`;
  if (m.bestCups > 0) return `Bài này vẫn giữ ${m.bestCups} cúp.`;
  return "Chưa đủ 50% để nhận cúp, hãy làm lại.";
}
