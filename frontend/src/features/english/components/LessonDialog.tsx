import { useCallback } from "react";
import { useResource } from "../../../shared/hooks/useResource";
import { Dialog, ErrorBanner, Skeleton } from "../../../shared/ui";
import { getLesson } from "../api";

const LETTERS = ["A", "B", "C", "D"];

/** One lesson as written: why it is wrong, the formula, examples, and ten questions with their answers. */
export function LessonDialog({ id, onClose }: { id: string; onClose: () => void }) {
  const load = useCallback(() => getLesson(id), [id]);
  const { data: lesson, loadError, reload } = useResource(load);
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
          <ol className="lesson-questions">
            {lesson.questions.map((q) => (
              <li key={q.id}>
                <p>{q.prompt}</p>
                <ul>
                  {q.options.map((o, i) => (
                    <li key={i}>
                      {LETTERS[i]}. {o}
                    </li>
                  ))}
                </ul>
                <p className="lesson-answer">
                  Đáp án đúng: {LETTERS[q.correctIndex]}. {q.explanation}
                </p>
              </li>
            ))}
          </ol>
        </article>
      )}
    </Dialog>
  );
}
