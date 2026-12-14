import { useCallback, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Card, ConfirmActions, Dialog, EmptyState, ErrorBanner, Skeleton } from "../../../shared/ui";
import { coverProblem, createCourse, deleteCourse, getCourse, listCourses, listSubjects, updateCourse, uploadCover } from "../api";
import { CourseCover } from "../components/CourseCover";
import { CourseForm } from "./CourseForm";
import { FileUpload } from "./FileUpload";
import { ManageLessons } from "./ManageLessons";

/**
 * The owner edits one course: its details and cover; a parent also its child courses, a child its lessons and their
 * parts (see {@link ManageLessons}).
 */
export function ManageCourse({ id, onOpen, onBack }: { id: string; onOpen: (id: string) => void; onBack: (parentId?: string) => void }) {
  const load = useCallback(() => getCourse(id), [id]);
  const { data, loadError, reload, loading } = useResource(load);
  const { data: all } = useResource(listCourses);
  const { data: subjects } = useResource(listSubjects);
  const [dialog, setDialog] = useState<"edit" | "new-child">();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const confirm = useConfirm();
  const levels = [...new Set((all ?? []).map((c) => c.level).filter((l): l is string => !!l))];
  const close = () => setDialog(undefined);

  async function act(action: () => Promise<unknown>, failed: string) {
    setBusy(true);
    setError(undefined);
    try {
      await action();
    } catch (e) {
      setError(errorMessage(e, failed));
    } finally {
      setBusy(false);
    }
  }

  const isParent = data?.course.parentId === null;
  return (
    <div className="courses">
      <Button variant="ghost" onClick={() => onBack(data?.parent?.id)} className="course-back">
        {data?.parent ? `← ${data.parent.title}` : "← Quản lý khóa học"}
      </Button>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được khóa học.</ErrorBanner>}
      {loading && <Skeleton height={240} />}
      {error && <ErrorBanner>{error}</ErrorBanner>}
      {data && (
        <>
          <Card className="manage-course">
            <div className="manage-cover">
              <CourseCover course={data.course} />
            </div>
            <div className="manage-course-info">
              <h1>{data.course.title}</h1>
              <p className="muted">{isParent ? (data.course.level ?? "Chưa có trình độ") : `Khóa con của ${data.parent?.title ?? ""}`}</p>
              {data.course.description && <p className="course-description">{data.course.description}</p>}
              <div className="manage-acts">
                <Button onClick={() => setDialog("edit")}>Sửa thông tin</Button>
                <FileUpload
                  label={data.course.coverUrl ? "Thay ảnh bìa" : "Tải ảnh bìa"}
                  accept="image/jpeg,image/png,image/webp"
                  problem={coverProblem}
                  upload={(file, progress) => uploadCover(id, file, progress)}
                  onDone={() => void reload()}
                />
                <ConfirmActions
                  confirm={confirm}
                  question={isParent ? "Xóa khóa học cùng mọi khóa con, bài, video và điểm? Không khôi phục được." : "Xóa khóa con cùng mọi bài, video và điểm? Không khôi phục được."}
                  deleteLabel="Xóa khóa học"
                  busy={busy}
                  onConfirm={() =>
                    void act(async () => {
                      await deleteCourse(id);
                      onBack(data.parent?.id);
                    }, "Không xóa được khóa học.")
                  }
                />
              </div>
            </div>
          </Card>

          {isParent ? (
            <>
              <div className="manage-lessons-head">
                <h2>Khóa học con</h2>
                <Button variant="primary" onClick={() => setDialog("new-child")}>
                  Thêm khóa học con
                </Button>
              </div>
              {data.children.length === 0 && <EmptyState message="Chưa có khóa học con." />}
              {data.children.length > 0 && (
                <Card>
                  <ul className="manage-list">
                    {data.children.map((c) => (
                      <li key={c.id} className="manage-row">
                        <span className="manage-main">
                          <strong>{c.title}</strong>
                          <span className="muted">{c.lessonCount} bài học</span>
                        </span>
                        <Button onClick={() => onOpen(c.id)} aria-label={`Sửa ${c.title}`}>
                          Sửa
                        </Button>
                      </li>
                    ))}
                  </ul>
                </Card>
              )}
            </>
          ) : (
            <ManageLessons courseId={id} lessons={data.lessons} onChanged={() => void reload()} />
          )}

          {dialog === "edit" && (
            <Dialog title="Sửa khóa học" onClose={close}>
              <CourseForm
                submitLabel="Lưu"
                initial={data.course}
                levels={levels}
                subjects={subjects ?? []}
                parentId={isParent ? undefined : (data.parent?.id ?? undefined)}
                onCancel={close}
                onSubmit={async (input) => {
                  await updateCourse(id, input);
                  close();
                  await reload();
                }}
              />
            </Dialog>
          )}
          {dialog === "new-child" && (
            <Dialog title="Thêm khóa học con" onClose={close}>
              <CourseForm
                submitLabel="Thêm khóa học con"
                levels={levels}
                subjects={subjects ?? []}
                parentId={id}
                onCancel={close}
                onSubmit={async (input) => {
                  const made = await createCourse(input);
                  close();
                  onOpen(made.id);
                }}
              />
            </Dialog>
          )}
        </>
      )}
    </div>
  );
}
