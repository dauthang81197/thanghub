import { useEffect, useState } from "react";
import { useIsPhone } from "../../shared/hooks/useIsPhone";
import { Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { TaskCards } from "./components/TaskCards";
import { TaskForm } from "./components/TaskForm";
import { TaskTable } from "./components/TaskTable";
import { useTasks } from "./useTasks";
import "./tasks.css";

export function TasksPage() {
  const actions = useTasks();
  const { tasks, options, loadError, notice, reload } = actions;
  const phone = useIsPhone();
  const [fresh, setFresh] = useState<string>();
  const [open, setOpen] = useState<string>();
  const opened = tasks?.find((t) => t.id === open);

  // The new row has opened on its name by now; a later remount of it must not do so again.
  useEffect(() => {
    if (fresh) setFresh(undefined);
  }, [fresh]);

  const add = () =>
    void actions.add((id) => {
      setFresh(id);
      if (phone) setOpen(id);
    });

  return (
    <section className="tasks" aria-busy={tasks === null && !loadError}>
      <PageHeader title="Task" action={tasks === null ? undefined : { label: "New", onClick: add }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách task, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}

      {tasks === null ? (
        !loadError && <Skeleton />
      ) : tasks.length === 0 ? (
        <EmptyState message="Chưa có task nào. Tạo task đầu tiên của bạn." action={{ label: "New", onClick: add }} />
      ) : phone ? (
        <TaskCards tasks={tasks} options={options} onOpen={setOpen} />
      ) : (
        <TaskTable actions={actions} tasks={tasks} fresh={fresh} />
      )}

      {opened && (
        <Dialog title="Sửa task" onClose={() => setOpen(undefined)}>
          <TaskForm task={opened} actions={actions} onClose={() => setOpen(undefined)} />
        </Dialog>
      )}
    </section>
  );
}
