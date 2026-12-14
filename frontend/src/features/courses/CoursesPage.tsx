import { useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { EmptyState, ErrorBanner, NavTabs, PageHeader, Skeleton, TextField } from "../../shared/ui";
import { TrophyIcon } from "../../shared/ui/icons";
import { type Course, listCourses, listSubjects } from "./api";
import { CourseCard } from "./components/CourseCard";
import { CoursePage } from "./CoursePage";
import { PartPlayer } from "./PartPlayer";
import "./courses.css";

const ALL = "\u0000all";
const OTHER = "Khác";
const SUBJECT_KEY = "thanghub.course.subject";

/**
 * Courses with video lessons and exercises. Where one is comes from the query, so a reload or Back stays put:
 * `?course=` a parent course (its child courses) or a child course (its lessons with their parts), `&part=` one part
 * to learn. Making and editing courses is {@link CourseAdminPage}'s.
 */
export function CoursesPage({
  search,
  onGo,
  onManage,
  dataVersion = 0,
}: {
  search: string;
  onGo: (query: string) => void;
  /** Opens the course admin, on one course or on the list. */
  onManage: (courseId?: string) => void;
  dataVersion?: number;
}) {
  const params = new URLSearchParams(search);
  const course = params.get("course");
  const part = params.get("part");

  if (part) {
    return (
      <PartPlayer
        key={part}
        partId={part}
        onOpen={(id) => onGo(`?course=${course ?? ""}&part=${id}`)}
        onExit={(courseId) => onGo(`?course=${courseId}`)}
      />
    );
  }
  if (course) {
    return (
      <CoursePage
        key={course}
        courseId={course}
        dataVersion={dataVersion}
        onBack={(parentId) => onGo(parentId ? `?course=${parentId}` : "")}
        onOpenCourse={(id) => onGo(`?course=${id}`)}
        onOpenPart={(id) => onGo(`?course=${course}&part=${id}`)}
        onManage={() => onManage(course)}
      />
    );
  }
  return <Catalog dataVersion={dataVersion} onOpen={(id) => onGo(`?course=${id}`)} onManage={() => onManage()} />;
}

function Catalog({ dataVersion, onOpen, onManage }: { dataVersion: number; onOpen: (id: string) => void; onManage: () => void }) {
  const { data: all, loadError, reload, loading } = useResource(listCourses);
  const { data: subjects } = useResource(listSubjects);
  useOnBump(dataVersion, () => void reload());
  const [chosen, setChosen] = useState(() => window.localStorage.getItem(SUBJECT_KEY) ?? "");
  const [level, setLevel] = useState(ALL);
  const [query, setQuery] = useState("");

  // The remembered subject can be gone; the first one stands in.
  const subject = subjects?.find((s) => s.id === chosen)?.id ?? subjects?.[0]?.id;
  const courses = all === null ? null : all.filter((c) => subject === undefined || c.subjectId === subject);
  const pick = (id: string) => {
    window.localStorage.setItem(SUBJECT_KEY, id);
    setChosen(id);
    setLevel(ALL);
  };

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
      <PageHeader title="Khóa học" action={{ label: "Tạo và sửa khóa học", onClick: onManage }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách khóa học.</ErrorBanner>}
      {loading && <Skeleton height={240} />}
      {subjects && subjects.length > 1 && (
        <NavTabs
          label="Môn học"
          value={subject ?? ""}
          onChange={pick}
          options={subjects.map((s) => ({ value: s.id, label: s.name }))}
        />
      )}
      {all?.length === 0 && <EmptyState message="Chưa có khóa học nào." action={{ label: "Tạo khóa học", onClick: onManage }} />}
      {all !== null && all.length > 0 && courses?.length === 0 && (
        <EmptyState message="Môn học này chưa có khóa học." action={{ label: "Tạo khóa học", onClick: onManage }} />
      )}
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
                    <CourseCard course={c} onOpen={() => onOpen(c.id)} />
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
