import { ManageCourse } from "./manage/ManageCourse";
import { ManageCourses } from "./manage/ManageCourses";
import "./courses.css";

/** Cấu hình › Tạo khóa học: the owner's list of courses (`?course=<id>` opens one to edit its lessons). */
export function CourseAdminPage({ search, onGo }: { search: string; onGo: (query: string) => void }) {
  const course = new URLSearchParams(search).get("course");
  if (course) return <ManageCourse id={course} onBack={() => onGo("")} />;
  return <ManageCourses onOpen={(id) => onGo(`?course=${id}`)} />;
}
