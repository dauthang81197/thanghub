import { useEffect, useState } from "react";
import { useIsPhone } from "../../shared/hooks/useIsPhone";
import { Button, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import type { Property } from "./api";
import { ColumnDialog } from "./components/ColumnDialog";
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
  const [columns, setColumns] = useState<{ column: Property | null; fromList: boolean }>();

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

      {/* Without table headings to press (a phone, or no task yet) the columns are reached from here. */}
      {tasks !== null && (phone || tasks.length === 0) && (
        <div className="column-open">
          <Button onClick={() => setColumns({ column: null, fromList: true })}>Cột</Button>
        </div>
      )}

      {tasks === null ? (
        !loadError && <Skeleton />
      ) : tasks.length === 0 ? (
        <EmptyState message="Chưa có task nào. Tạo task đầu tiên của bạn." action={{ label: "New", onClick: add }} />
      ) : phone ? (
        <TaskCards tasks={tasks} options={options} onOpen={setOpen} />
      ) : (
        <TaskTable actions={actions} tasks={tasks} fresh={fresh} onColumn={(column) => setColumns({ column, fromList: false })} />
      )}

      {columns && (
        <ColumnDialog
          {...columns}
          actions={actions}
          onColumn={(column) => setColumns({ column, fromList: columns.fromList })}
          onClose={() => setColumns(undefined)}
        />
      )}

      {opened && (
        <Dialog title="Sửa task" onClose={() => setOpen(undefined)}>
          <TaskForm task={opened} actions={actions} onClose={() => setOpen(undefined)} />
        </Dialog>
      )}
    </section>
  );
}
