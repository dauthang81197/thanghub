import { useState } from "react";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Card, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../../shared/ui";
import { createCourse, listCourses, listSubjects } from "../api";
import { CourseForm } from "./CourseForm";
import { ManageSubjects } from "./ManageSubjects";

/** The owner's list of parent courses: make a new one, or open one to edit its child courses. */
export function ManageCourses({ onOpen }: { onOpen: (id: string) => void }) {
  const { data: courses, loadError, reload, loading } = useResource(listCourses);
  const { data: subjects, reload: reloadSubjects } = useResource(listSubjects);
  const [adding, setAdding] = useState(false);
  const subjectName = (id: string | null) => subjects?.find((s) => s.id === id)?.name;
  const levels = [...new Set((courses ?? []).map((c) => c.level).filter((l): l is string => !!l))];

  return (
    <div className="courses">
      <PageHeader title="Quản lý khóa học" action={{ label: "Tạo khóa học", onClick: () => setAdding(true) }} />
      {subjects && (
        <ManageSubjects
          subjects={subjects}
          onChanged={() => {
            void reloadSubjects();
            void reload();
          }}
        />
      )}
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
                  <span className="muted">{[subjectName(c.subjectId), c.level, `${c.childCount} khóa học con`, `${c.lessonCount} bài học`].filter(Boolean).join(" · ")}</span>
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
            subjects={subjects ?? []}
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
