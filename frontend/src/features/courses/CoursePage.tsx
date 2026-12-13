import { useCallback } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, EmptyState, ErrorBanner, Skeleton } from "../../shared/ui";
import { type CourseDetail, getCourse, type PartRow } from "./api";
import { CourseCard } from "./components/CourseCard";
import { CourseCover } from "./components/CourseCover";
import { CourseProgress, Cups } from "./components/Cups";

export const lessonNumber = (position: number) => String(position).padStart(2, "0");

/** What a part holds, in words. */
export function partContents(p: Pick<PartRow, "hasVideo" | "hasPdf" | "blanks">) {
  const parts = [p.hasVideo ? "Video" : null, p.hasPdf ? "PDF" : null, p.blanks > 0 ? `${p.blanks} chỗ trống` : null].filter(Boolean);
  return parts.length ? parts.join(" · ") : "Chưa có nội dung";
}

/**
 * One course: a parent shows its child courses; a child shows its lessons, each with its parts to open. The course
 * and its progress are beside them.
 */
export function CoursePage({
  courseId,
  dataVersion,
  onBack,
  onOpenCourse,
  onOpenPart,
  onManage,
}: {
  courseId: string;
  dataVersion: number;
  /** Back to the parent course, or to every course when there is none. */
  onBack: (parentId?: string) => void;
  onOpenCourse: (id: string) => void;
  onOpenPart: (id: string) => void;
  onManage: () => void;
}) {
  const load = useCallback(() => getCourse(courseId), [courseId]);
  const { data, loadError, reload, loading } = useResource(load);
  useOnBump(dataVersion, () => void reload());

  return (
    <div className="courses courses-wide">
      <Button variant="ghost" onClick={() => onBack(data?.parent?.id)} className="course-back">
        {data?.parent ? `← ${data.parent.title}` : "← Tất cả khóa học"}
      </Button>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được khóa học.</ErrorBanner>}
      {loading && <Skeleton height={240} />}
      {data && (
        <div className="course-detail">
          {data.course.parentId === null ? (
            <Children data={data} onOpen={onOpenCourse} onManage={onManage} />
          ) : (
            <Lessons data={data} onOpenPart={onOpenPart} onManage={onManage} />
          )}
          <aside className="course-side">
            <Card className="course-side-card">
              <CourseCover course={data.course} />
              <h2>{data.course.title}</h2>
              {data.course.level && <p className="muted">{data.course.level}</p>}
              <CourseProgress done={data.course.doneParts} graded={data.course.gradedParts} />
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

function Children({ data, onOpen, onManage }: { data: CourseDetail; onOpen: (id: string) => void; onManage: () => void }) {
  return (
    <section className="course-lessons" aria-label="Các khóa học con">
      <div className="course-lessons-head">
        <h1>Các khóa học</h1>
        <span className="muted">{data.children.length} khóa</span>
      </div>
      {data.children.length === 0 && <EmptyState message="Khóa này chưa có khóa học con." action={{ label: "Thêm khóa học con", onClick: onManage }} />}
      <ul className="course-grid">
        {data.children.map((c) => (
          <li key={c.id}>
            <CourseCard course={c} onOpen={() => onOpen(c.id)} />
          </li>
        ))}
      </ul>
    </section>
  );
}

function Lessons({ data, onOpenPart, onManage }: { data: CourseDetail; onOpenPart: (id: string) => void; onManage: () => void }) {
  return (
    <section className="course-lessons" aria-label="Danh sách bài học">
      <div className="course-lessons-head">
        <h1>Danh sách bài học</h1>
        <span className="muted">{data.lessons.length} bài</span>
      </div>
      {data.lessons.length === 0 && <EmptyState message="Khóa này chưa có bài học." action={{ label: "Thêm bài học", onClick: onManage }} />}
      <ol className="lesson-list">
        {data.lessons.map((l) => (
          <li key={l.id} className="lesson-block">
            <h2 className="lesson-heading">
              <span className="lesson-no small" aria-hidden="true">
                {lessonNumber(l.position)}
              </span>
              {l.title}
            </h2>
            {l.documents.length > 0 && (
              <ul className="lesson-docs" aria-label={`Tài liệu của ${l.title}`}>
                {l.documents.map((d) => (
                  <li key={d.id}>
                    <a href={d.url} target="_blank" rel="noopener noreferrer">
                      📎 {d.title}
                    </a>
                  </li>
                ))}
              </ul>
            )}
            {l.parts.length === 0 && <p className="muted">Bài này chưa có part.</p>}
            <ul className="part-list">
              {l.parts.map((p) => (
                <li key={p.id}>
                  <button type="button" className="lesson-row" onClick={() => onOpenPart(p.id)}>
                    <span className="lesson-no" aria-hidden="true">
                      {p.position}
                      <small>Part</small>
                    </span>
                    <span className="lesson-main">
                      <span className="lesson-title">{p.title}</span>
                      <span className="muted">{partContents(p)}</span>
                    </span>
                    <span className="lesson-score">
                      {p.bestScore === null ? (
                        <span className="muted">Chưa làm</span>
                      ) : (
                        <>
                          <Cups count={p.cups} /> Điểm cao nhất {p.bestScore}/{p.total}
                        </>
                      )}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          </li>
        ))}
      </ol>
    </section>
  );
}
