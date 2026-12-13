import { useCallback, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Card, ConfirmActions, Dialog, EmptyState, ErrorBanner, Skeleton } from "../../../shared/ui";
import {
  addLesson,
  coverProblem,
  deleteCourse,
  deleteLesson,
  getCourse,
  getLessonSource,
  type LessonRow,
  type LessonSource,
  listCourses,
  reorderLessons,
  updateCourse,
  updateLesson,
  uploadCover,
  uploadVideo,
  videoProblem,
} from "../api";
import { CourseCover } from "../components/CourseCover";
import { lessonContents, lessonNumber } from "../CourseLessonsPage";
import { CourseForm } from "./CourseForm";
import { FileUpload } from "./FileUpload";
import { LessonForm } from "./LessonForm";

type Editing = { kind: "course" } | { kind: "new-lesson" } | { kind: "lesson"; source: LessonSource };

/** The owner edits one course: its details and cover, and its lessons with their order, videos and exercises. */
export function ManageCourse({ id, onBack }: { id: string; onBack: () => void }) {
  const load = useCallback(() => getCourse(id), [id]);
  const { data, loadError, reload, loading } = useResource(load);
  const { data: all } = useResource(listCourses);
  const [editing, setEditing] = useState<Editing>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const confirm = useConfirm();
  const levels = [...new Set((all ?? []).map((c) => c.level).filter((l): l is string => !!l))];
  const close = () => setEditing(undefined);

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

  const move = (lessons: LessonRow[], from: number, to: number) => {
    const ids = lessons.map((l) => l.id);
    [ids[from], ids[to]] = [ids[to], ids[from]];
    return act(async () => {
      await reorderLessons(id, ids);
      await reload();
    }, "Không đổi được thứ tự, hãy thử lại.");
  };

  const edit = (lessonId: string) =>
    act(async () => setEditing({ kind: "lesson", source: await getLessonSource(lessonId) }), "Không mở được bài học.");

  return (
    <div className="courses">
      <Button variant="ghost" onClick={onBack} className="course-back">
        ← Quản lý khóa học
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
              <p className="muted">{data.course.level ?? "Chưa có trình độ"}</p>
              {data.course.description && <p className="course-description">{data.course.description}</p>}
              <div className="manage-acts">
                <Button onClick={() => setEditing({ kind: "course" })}>Sửa thông tin</Button>
                <FileUpload
                  label={data.course.coverUrl ? "Thay ảnh bìa" : "Tải ảnh bìa"}
                  accept="image/jpeg,image/png,image/webp"
                  problem={coverProblem}
                  upload={(file, progress) => uploadCover(id, file, progress)}
                  onDone={() => void reload()}
                />
                <ConfirmActions
                  confirm={confirm}
                  question="Xóa khóa học, mọi bài, video và điểm? Không khôi phục được."
                  deleteLabel="Xóa khóa học"
                  busy={busy}
                  onConfirm={() =>
                    void act(async () => {
                      await deleteCourse(id);
                      onBack();
                    }, "Không xóa được khóa học.")
                  }
                />
              </div>
            </div>
          </Card>

          <div className="manage-lessons-head">
            <h2>Bài học</h2>
            <Button variant="primary" onClick={() => setEditing({ kind: "new-lesson" })}>
              Thêm bài học
            </Button>
          </div>
          {data.lessons.length === 0 && <EmptyState message="Khóa này chưa có bài học." />}
          {data.lessons.length > 0 && (
            <Card>
              <ol className="manage-list">
                {data.lessons.map((l, n) => (
                  <ManageLessonRow
                    key={l.id}
                    lesson={l}
                    busy={busy}
                    onUp={n > 0 ? () => void move(data.lessons, n, n - 1) : undefined}
                    onDown={n < data.lessons.length - 1 ? () => void move(data.lessons, n, n + 1) : undefined}
                    onEdit={() => void edit(l.id)}
                    onDelete={() =>
                      act(async () => {
                        await deleteLesson(l.id);
                        await reload();
                      }, "Không xóa được bài học.")
                    }
                    onChanged={() => void reload()}
                  />
                ))}
              </ol>
            </Card>
          )}

          {editing?.kind === "course" && (
            <Dialog title="Sửa khóa học" onClose={close}>
              <CourseForm
                submitLabel="Lưu"
                initial={data.course}
                levels={levels}
                onCancel={close}
                onSubmit={async (input) => {
                  await updateCourse(id, input);
                  close();
                  await reload();
                }}
              />
            </Dialog>
          )}
          {editing?.kind === "new-lesson" && (
            <Dialog title="Thêm bài học" onClose={close}>
              <LessonForm
                submitLabel="Thêm bài học"
                onCancel={close}
                onSubmit={async (input) => {
                  await addLesson(id, input);
                  close();
                  await reload();
                }}
              />
            </Dialog>
          )}
          {editing?.kind === "lesson" && (
            <Dialog title="Sửa bài học" onClose={close}>
              <LessonForm
                submitLabel="Lưu"
                initial={editing.source}
                onCancel={close}
                onSubmit={async (input) => {
                  await updateLesson(editing.source.id, input);
                  close();
                  await reload();
                }}
              />
            </Dialog>
          )}
        </>
      )}
    </div>
  );
}

function ManageLessonRow({
  lesson,
  busy,
  onUp,
  onDown,
  onEdit,
  onDelete,
  onChanged,
}: {
  lesson: LessonRow;
  busy: boolean;
  onUp?: () => void;
  onDown?: () => void;
  onEdit: () => void;
  onDelete: () => Promise<void>;
  onChanged: () => void;
}) {
  const confirm = useConfirm();
  return (
    <li className="manage-row">
      <span className="lesson-no small" aria-hidden="true">
        {lessonNumber(lesson.position)}
      </span>
      <span className="manage-main">
        <strong>{lesson.title}</strong>
        <span className="muted">{lessonContents(lesson)}</span>
      </span>
      <span className="manage-acts">
        <Button variant="ghost" aria-label={`Đưa ${lesson.title} lên`} disabled={!onUp || busy} onClick={onUp}>
          ↑
        </Button>
        <Button variant="ghost" aria-label={`Đưa ${lesson.title} xuống`} disabled={!onDown || busy} onClick={onDown}>
          ↓
        </Button>
        <Button onClick={onEdit}>Sửa</Button>
        <FileUpload
          label={lesson.hasVideo ? "Thay video" : "Tải video"}
          accept="video/mp4,video/webm"
          problem={videoProblem}
          upload={(file, progress) => uploadVideo(lesson.id, file, progress)}
          onDone={onChanged}
        />
        <ConfirmActions
          confirm={confirm}
          question="Xóa bài này cùng video và điểm?"
          deleteAriaLabel={`Xóa ${lesson.title}`}
          busy={busy}
          onConfirm={() => void onDelete()}
        />
      </span>
    </li>
  );
}
