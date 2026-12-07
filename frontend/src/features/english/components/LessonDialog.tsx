import { useCallback, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Dialog, ErrorBanner, FormError, Skeleton } from "../../../shared/ui";
import { type Marked, getLesson, submitAttempt } from "../api";

const LETTERS = ["A", "B", "C", "D"];

/** One lesson as written, then its ten questions; the right answers appear only after the answers are handed in. */
export function LessonDialog({ id, onClose, onMarked }: { id: string; onClose: () => void; onMarked?: () => void }) {
  const load = useCallback(() => getLesson(id), [id]);
  const { data: lesson, loadError, reload } = useResource(load);
  const [chosen, setChosen] = useState<Record<string, number>>({});
  const [marked, setMarked] = useState<Marked>();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();

  const questions = lesson?.questions ?? [];
  const complete = questions.length > 0 && questions.every((q) => chosen[q.id] !== undefined);

  async function send() {
    setSending(true);
    setError(undefined);
    try {
      setMarked(await submitAttempt(id, questions.map((q) => chosen[q.id])));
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
                            disabled={marked !== undefined}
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
            <Button variant="primary" disabled={!complete || sending} onClick={() => void send()}>
              {sending ? "Đang chấm…" : "Nộp bài"}
            </Button>
          )}
        </article>
      )}
    </Dialog>
  );
}
