import { ManageCourse } from "./manage/ManageCourse";
import { ManageCourses } from "./manage/ManageCourses";
import "./courses.css";

/**
 * Cấu hình › Tạo khóa học: the owner's list of parent courses; `?course=<id>` opens a course (a parent's child courses,
 * or a child's lessons and parts) to edit.
 */
export function CourseAdminPage({ search, onGo }: { search: string; onGo: (query: string) => void }) {
  const course = new URLSearchParams(search).get("course");
  if (course) {
    return <ManageCourse key={course} id={course} onOpen={(id) => onGo(`?course=${id}`)} onBack={(parentId) => onGo(parentId ? `?course=${parentId}` : "")} />;
  }
  return <ManageCourses onOpen={(id) => onGo(`?course=${id}`)} />;
}
