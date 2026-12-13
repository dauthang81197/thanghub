import type { Course } from "../api";

/** The cover image, or a plain tinted block with the title when the course has none (or its link failed). */
export function CourseCover({ course }: { course: Pick<Course, "title" | "level" | "coverUrl"> }) {
  return course.coverUrl ? (
    <img className="course-cover" src={course.coverUrl} alt="" />
  ) : (
    <span className="course-cover course-cover-plain" aria-hidden="true">
      {course.level && <span className="course-cover-level">{course.level}</span>}
      <span className="course-cover-title">{course.title}</span>
    </span>
  );
}
