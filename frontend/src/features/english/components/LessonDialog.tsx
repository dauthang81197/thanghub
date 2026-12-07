import { useCallback, useEffect, useRef, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, ConfirmActions, Dialog, ErrorBanner, FormError, Skeleton } from "../../../shared/ui";
import { type Marked, getLesson, regenerateLesson, submitAttempt } from "../api";

const LETTERS = ["A", "B", "C", "D"];

/** One lesson as written, then its ten questions; the right answers appear only after the answers are handed in. */
export function LessonDialog({
  id,
  onClose,
  onMarked,
  pollMs = 3000,
}: {
  id: string;
  onClose: () => void;
  onMarked?: () => void;
  pollMs?: number;
}) {
  const load = useCallback(() => getLesson(id), [id]);
  const { data: lesson, loadError, reload } = useResource(load);
  const [chosen, setChosen] = useState<Record<string, number>>({});
  const [marked, setMarked] = useState<Marked>();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();

  const confirm = useConfirm();
  const [rewriting, setRewriting] = useState(false);
  const [notice, setNotice] = useState<string>();
  const versionBefore = useRef<number | undefined>(undefined);
  const { regenerating } = lesson ?? {};

  // while the server writes the lesson again, ask now and then until it is done
  useEffect(() => {
    if (!rewriting && !regenerating) return;
    const timer = setInterval(() => void reload(), pollMs);
    return () => clearInterval(timer);
  }, [rewriting, regenerating, pollMs, reload]);

  useEffect(() => {
    // opened while the server was already writing it again: follow it the same way
    if (!rewriting && regenerating && lesson) {
      versionBefore.current = lesson.version;
      setRewriting(true);
    }
  }, [rewriting, regenerating, lesson]);

  useEffect(() => {
    if (!rewriting || !lesson || regenerating) return;
    setRewriting(false);
    onMarked?.();
    if (lesson.version !== versionBefore.current) {
      setChosen({});
      setMarked(undefined);
      setNotice("Đã viết lại bài và 10 câu hỏi mới.");
    } else {
      setNotice("Chưa viết lại được, bài cũ được giữ nguyên. Hãy thử lại sau.");
    }
  }, [rewriting, lesson, regenerating, onMarked]);

  async function rewrite() {
    setError(undefined);
    setNotice(undefined);
    try {
      versionBefore.current = lesson?.version;
      await regenerateLesson(id);
      // look at the lesson as it is now before judging the outcome
      await reload();
      setRewriting(true);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const questions = lesson?.questions ?? [];
  const complete = questions.length > 0 && questions.every((q) => chosen[q.id] !== undefined);

  async function send() {
    setSending(true);
    setError(undefined);
    try {
      setMarked(await submitAttempt(id, questions.map((q) => chosen[q.id]), lesson?.version));
      onMarked?.();
      void reload();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSending(false);
    }
  }

  function again() {
    setMarked(undefined);
    setChosen({});
  }

  const result = (qid: string) => marked?.results.find((r) => r.questionId === qid);

  return (
    <Dialog title={lesson?.topic ?? "Bài ôn"} onClose={onClose}>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được bài ôn, hãy thử lại.</ErrorBanner>}
      {lesson === null ? (
        !loadError && <Skeleton />
      ) : (
        <article className="lesson">
          <h3>Diễn giải</h3>
          <p>{lesson.explanation}</p>
          <h3>Công thức</h3>
          <p className="lesson-formula">{lesson.formula}</p>
          <h3>Lưu ý</h3>
          <p>{lesson.tips}</p>
          <h3>Ví dụ</h3>
          <ul className="lesson-examples">
            {lesson.examples.map((e, i) => (
              <li key={i}>
                <span>Sai: {e.wrong}</span>
                <span>Đúng: {e.right}</span>
              </li>
            ))}
          </ul>
          <h3>Trắc nghiệm ({lesson.questions.length} câu)</h3>
          {lesson.passed && <p className="lesson-passed">Đã đạt, điểm cao nhất {lesson.bestScore}/{lesson.questions.length}.</p>}
          <ol className="lesson-questions">
            {lesson.questions.map((q) => {
              const r = result(q.id);
              return (
                <li key={q.id}>
                  <p>{q.prompt}</p>
                  <ul>
                    {q.options.map((o, i) => (
                      <li key={i}>
                        <label>
                          <input
                            type="radio"
                            name={q.id}
                            checked={chosen[q.id] === i}
                            disabled={marked !== undefined || rewriting || regenerating}
                            onChange={() => setChosen({ ...chosen, [q.id]: i })}
                          />{" "}
                          {LETTERS[i]}. {o}
                        </label>
                      </li>
                    ))}
                  </ul>
                  {r && (
                    <p className="lesson-answer" data-right={r.chosen === r.correctIndex}>
                      {r.chosen === r.correctIndex ? "Đúng." : `Sai, đáp án đúng: ${LETTERS[r.correctIndex]}.`} {r.explanation}
                    </p>
                  )}
                </li>
              );
            })}
          </ol>
          <FormError message={error} />
          {notice && <p role="status" className="lesson-passed">{notice}</p>}
          {rewriting || lesson.regenerating ? (
            <p role="status" className="lesson-passed">Đang viết lại bài…</p>
          ) : (
            !lesson.passed && (
              <div className="lesson-rewrite">
                <ConfirmActions
                  confirm={confirm}
                  question="Viết lại cả bài và 10 câu hỏi? Điểm đã nộp vẫn được giữ."
                  confirmLabel="Xác nhận viết lại"
                  cancelLabel="Hủy"
                  deleteLabel="Câu hỏi sai? Viết lại bài"
                  onConfirm={() => {
                    confirm.cancel();
                    void rewrite();
                  }}
                />
              </div>
            )
          )}
          {marked ? (
            <div className="lesson-result" role="status">
              <p>
                Điểm: {marked.score}/{marked.total}.{" "}
                {marked.passed
                  ? marked.taskDone
                    ? "Đạt, task ôn đã xong."
                    : "Đạt. Task ôn chưa tự xong được; bạn có thể đổi trạng thái task bằng tay."
                  : "Chưa đạt, cần từ 8/10. Xem đáp án rồi làm lại."}
              </p>
              {!marked.passed && <Button onClick={again}>Làm lại</Button>}
            </div>
          ) : (
            <Button variant="primary" disabled={!complete || sending || rewriting || lesson.regenerating} onClick={() => void send()}>
              {sending ? "Đang chấm…" : "Nộp bài"}
            </Button>
          )}
        </article>
      )}
    </Dialog>
  );
}
