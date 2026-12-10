import { useState } from "react";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Card, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../../shared/ui";
import { createCourse, listCourses } from "../api";
import { CourseForm } from "./CourseForm";

/** The owner's list of courses: make a new one, or open one to edit its lessons. */
export function ManageCourses({ onOpen, onDone }: { onOpen: (id: string) => void; onDone: () => void }) {
  const { data: courses, loadError, reload, loading } = useResource(listCourses);
  const [adding, setAdding] = useState(false);
  const levels = [...new Set((courses ?? []).map((c) => c.level).filter((l): l is string => !!l))];

  return (
    <div className="courses">
      <Button variant="ghost" onClick={onDone} className="course-back">
        ← Về trang khóa học
      </Button>
      <PageHeader title="Quản lý khóa học" action={{ label: "Tạo khóa học", onClick: () => setAdding(true) }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách khóa học.</ErrorBanner>}
      {loading && <Skeleton />}
      {courses?.length === 0 && <EmptyState message="Chưa có khóa học nào." action={{ label: "Tạo khóa học", onClick: () => setAdding(true) }} />}
      {courses && courses.length > 0 && (
        <Card>
          <ul className="manage-list">
            {courses.map((c) => (
              <li key={c.id} className="manage-row">
                <span className="manage-main">
                  <strong>{c.title}</strong>
                  <span className="muted">
                    {[c.level, `${c.lessonCount} bài học`].filter(Boolean).join(" · ")}
                  </span>
                </span>
                <Button onClick={() => onOpen(c.id)}>Sửa</Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {adding && (
        <Dialog title="Tạo khóa học" onClose={() => setAdding(false)}>
          <CourseForm
            submitLabel="Tạo khóa học"
            levels={levels}
            onCancel={() => setAdding(false)}
            onSubmit={async (input) => {
              const made = await createCourse(input);
              onOpen(made.id);
            }}
          />
        </Dialog>
      )}
    </div>
  );
}
