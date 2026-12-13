import type { Course } from "../api";
import { CourseCover } from "./CourseCover";
import { CourseProgress } from "./Cups";

/** A course as a card: cover, name, how much is in it, how far along and how many cups. */
export function CourseCard({ course, onOpen }: { course: Course; onOpen: () => void }) {
  const inside = course.childCount > 0 ? `${course.childCount} khóa học · ${course.lessonCount} bài học` : `${course.lessonCount} bài học`;
  return (
    <button type="button" className="course-card" onClick={onOpen}>
      <CourseCover course={course} />
      <span className="course-card-title">{course.title}</span>
      <span className="muted">{inside}</span>
      <CourseProgress done={course.doneParts} graded={course.gradedParts} />
      {course.cups > 0 && <span className="muted">{course.cups} cúp</span>}
    </button>
  );
}
