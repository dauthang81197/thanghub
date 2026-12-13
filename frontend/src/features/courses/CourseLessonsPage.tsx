import { useCallback } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, EmptyState, ErrorBanner, Skeleton } from "../../shared/ui";
import { getCourse, type LessonRow } from "./api";
import { CourseCover } from "./components/CourseCover";
import { CourseProgress, Cups } from "./components/Cups";

export const lessonNumber = (position: number) => String(position).padStart(2, "0");

/** What a lesson holds, in words. */
export function lessonContents(l: Pick<LessonRow, "hasVideo" | "blanks">) {
  const parts = [l.hasVideo ? "Video" : null, l.blanks > 0 ? `${l.blanks} chỗ trống` : null].filter(Boolean);
  return parts.length ? parts.join(" · ") : "Chưa có nội dung";
}

/** The lessons of a course in order, each with its best score, and the course beside them. */
export function CourseLessonsPage({
  courseId,
  dataVersion,
  onBack,
  onOpen,
  onManage,
}: {
  courseId: string;
  dataVersion: number;
  onBack: () => void;
  onOpen: (lessonId: string) => void;
  onManage: () => void;
}) {
  const load = useCallback(() => getCourse(courseId), [courseId]);
  const { data, loadError, reload, loading } = useResource(load);
  useOnBump(dataVersion, () => void reload());

  return (
    <div className="courses courses-wide">
      <Button variant="ghost" onClick={onBack} className="course-back">
        ← Tất cả khóa học
      </Button>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được khóa học.</ErrorBanner>}
      {loading && <Skeleton height={240} />}
      {data && (
        <div className="course-detail">
          <section className="course-lessons" aria-label="Danh sách bài học">
            <div className="course-lessons-head">
              <h1>Danh sách bài học</h1>
              <span className="muted">{data.lessons.length} bài</span>
            </div>
            {data.lessons.length === 0 && <EmptyState message="Khóa này chưa có bài học." action={{ label: "Thêm bài học", onClick: onManage }} />}
            <ol className="lesson-list">
              {data.lessons.map((l) => (
                <li key={l.id}>
                  <button type="button" className="lesson-row" onClick={() => onOpen(l.id)}>
                    <span className="lesson-no" aria-hidden="true">
                      {lessonNumber(l.position)}
                      <small>Bài</small>
                    </span>
                    <span className="lesson-main">
                      <span className="lesson-title">{l.title}</span>
                      <span className="muted">{lessonContents(l)}</span>
                    </span>
                    <span className="lesson-score">
                      {l.bestScore === null ? (
                        <span className="muted">Chưa làm</span>
                      ) : (
                        <>
                          <Cups count={l.cups} /> Điểm cao nhất {l.bestScore}/{l.total}
                        </>
                      )}
                    </span>
                  </button>
                </li>
              ))}
            </ol>
          </section>
          <aside className="course-side">
            <Card className="course-side-card">
              <CourseCover course={data.course} />
              <h2>{data.course.title}</h2>
              {data.course.level && <p className="muted">{data.course.level}</p>}
              <CourseProgress done={data.course.doneLessons} graded={data.course.gradedLessons} />
              {data.course.cups > 0 && <p>{data.course.cups} cúp</p>}
              {data.course.description && <p className="course-description">{data.course.description}</p>}
              <Button onClick={onManage}>Sửa khóa học</Button>
            </Card>
          </aside>
        </div>
      )}
    </div>
  );
}
