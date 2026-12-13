import { useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { EmptyState, ErrorBanner, NavTabs, PageHeader, Skeleton, TextField } from "../../shared/ui";
import { TrophyIcon } from "../../shared/ui/icons";
import { type Course, listCourses } from "./api";
import { CourseCover } from "./components/CourseCover";
import { CourseProgress } from "./components/Cups";
import { CourseLessonsPage } from "./CourseLessonsPage";
import { LessonPlayer } from "./LessonPlayer";
import { ManageCourse } from "./manage/ManageCourse";
import { ManageCourses } from "./manage/ManageCourses";
import "./courses.css";

const ALL = "\u0000all";
const OTHER = "Khác";

/**
 * Courses with video lessons and exercises. Where one is comes from the query, so a reload or Back stays put:
 * `?course=` the lessons of a course, `&lesson=` one lesson, `?manage=all` or `?manage=<id>` the owner's editing.
 */
export function CoursesPage({ search, onGo, dataVersion = 0 }: { search: string; onGo: (query: string) => void; dataVersion?: number }) {
  const params = new URLSearchParams(search);
  const course = params.get("course");
  const lesson = params.get("lesson");
  const manage = params.get("manage");

  if (manage === "all") return <ManageCourses onOpen={(id) => onGo(`?manage=${id}`)} onDone={() => onGo("")} />;
  if (manage) return <ManageCourse id={manage} onBack={() => onGo("?manage=all")} />;
  if (course && lesson) {
    return (
      <LessonPlayer
        key={lesson}
        lessonId={lesson}
        onOpen={(id) => onGo(`?course=${course}&lesson=${id}`)}
        onExit={() => onGo(`?course=${course}`)}
      />
    );
  }
  if (course) {
    return (
      <CourseLessonsPage
        key={course}
        courseId={course}
        dataVersion={dataVersion}
        onBack={() => onGo("")}
        onOpen={(id) => onGo(`?course=${course}&lesson=${id}`)}
        onManage={() => onGo(`?manage=${course}`)}
      />
    );
  }
  return <Catalog dataVersion={dataVersion} onOpen={(id) => onGo(`?course=${id}`)} onManage={() => onGo("?manage=all")} />;
}

function Catalog({ dataVersion, onOpen, onManage }: { dataVersion: number; onOpen: (id: string) => void; onManage: () => void }) {
  const { data: courses, loadError, reload, loading } = useResource(listCourses);
  useOnBump(dataVersion, () => void reload());
  const [level, setLevel] = useState(ALL);
  const [query, setQuery] = useState("");

  const levels = groupByLevel(courses ?? []);
  const totalCups = (courses ?? []).reduce((sum, c) => sum + c.cups, 0);
  // The chosen level can vanish with its last course; fall back instead of showing nothing.
  if (courses !== null && level !== ALL && !levels.some(([l]) => l === level)) setLevel(ALL);
  const needle = query.trim().toLowerCase();
  const shown = levels
    .filter(([l]) => level === ALL || l === level)
    .map(([l, list]) => [l, list.filter((c) => needle === "" || c.title.toLowerCase().includes(needle))] as const)
    .filter(([, list]) => list.length > 0);

  return (
    <div className="courses courses-wide">
      <PageHeader title="Khóa học" action={{ label: "Quản lý khóa học", onClick: onManage }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách khóa học.</ErrorBanner>}
      {loading && <Skeleton height={240} />}
      {courses?.length === 0 && <EmptyState message="Chưa có khóa học nào." action={{ label: "Tạo khóa học", onClick: onManage }} />}
      {courses !== null && courses.length > 0 && (
        <>
          <p className="course-total" role="status">
            <TrophyIcon fontSize="small" aria-hidden="true" /> Tổng số cúp: <strong>{totalCups}</strong>
          </p>
          <div className="course-filters">
            <NavTabs
              label="Trình độ"
              value={level}
              onChange={setLevel}
              options={[{ value: ALL, label: "Tất cả trình độ" }, ...levels.map(([l]) => ({ value: l, label: l }))]}
            />
            <TextField label="Tìm khóa học" value={query} onValueChange={setQuery} type="search" className="course-search" />
          </div>
          {shown.length === 0 && <p className="muted">Không có khóa học nào khớp.</p>}
          {shown.map(([l, list]) => (
            <section key={l} className="course-level" aria-label={l}>
              <h2>{l}</h2>
              <p className="muted">{list.length} khóa học</p>
              <ul className="course-grid">
                {list.map((c) => (
                  <li key={c.id}>
                    <button type="button" className="course-card" onClick={() => onOpen(c.id)}>
                      <CourseCover course={c} />
                      <span className="course-card-title">{c.title}</span>
                      <span className="muted">{c.lessonCount} bài học</span>
                      <CourseProgress done={c.doneLessons} graded={c.gradedLessons} />
                      {c.cups > 0 && <span className="muted">{c.cups} cúp</span>}
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </>
      )}
    </div>
  );
}

/** Levels in the order they first appear; courses without one go last, under "Khác". */
export function groupByLevel(courses: Course[]): [string, Course[]][] {
  const groups = new Map<string, Course[]>();
  for (const c of courses) {
    const key = c.level ?? OTHER;
    groups.set(key, [...(groups.get(key) ?? []), c]);
  }
  const entries = [...groups.entries()];
  return [...entries.filter(([l]) => l !== OTHER), ...entries.filter(([l]) => l === OTHER)];
}
