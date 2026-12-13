import { useEffect, useRef, useState } from "react";
import { useIsPhone } from "../../shared/hooks/useIsPhone";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { Button, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { ColumnDialog } from "./components/ColumnDialog";
import { TagFilter } from "./components/TagFilter";
import { TaskCards } from "./components/TaskCards";
import { TaskForm } from "./components/TaskForm";
import { TaskTable } from "./components/TaskTable";
import { useTasks } from "./useTasks";
import "./tasks.css";

/**
 * `openId` is a task to show straight away, as asked for from elsewhere in the app. `dataVersion` goes up when
 * data was changed from outside the page.
 */
export function TasksPage({ openId, dataVersion = 0 }: { openId?: string; dataVersion?: number } = {}) {
  const actions = useTasks();
  const { tasks, options, loadError, notice, reload } = actions;
  const phone = useIsPhone();
  const [fresh, setFresh] = useState<string>();
  const [open, setOpen] = useState<string>();
  // Until the owner picks, the page is filtered by the default tags; tags deleted since then no longer count.
  const [pickedTags, setPickedTags] = useState<string[]>();
  const tagOptions = options.filter((o) => o.property === "tags");
  const known = (ids: string[]) => ids.filter((id) => tagOptions.some((o) => o.id === id));
  const filter = known(pickedTags ?? actions.defaultTags);
  // A task made while filtered has no tags yet; it stays in view instead of vanishing under the owner's hands.
  const [made, setMade] = useState<string[]>([]);
  const shown = tasks && (filter.length === 0 ? tasks : tasks.filter((t) => made.includes(t.id) || t.tags.some((id) => filter.includes(id))));
  const opened = tasks?.find((t) => t.id === open);
  const asked = useRef(openId);
  // The task and the view being looked at stay.
  useOnBump(dataVersion, () => void reload());

  useEffect(() => {
    const id = asked.current;
    if (!id || !tasks) return;
    asked.current = undefined;
    if (tasks.some((x) => x.id === id)) setOpen(id);
    else void actions.gone();
  }, [tasks, actions]);

  function closeTask() {
    setOpen(undefined);
    // The address no longer asks for it, so loading the page again does not bring it back.
    if (new URLSearchParams(window.location.search).has("task")) window.history.replaceState(window.history.state, "", window.location.pathname);
  }

  const [columns, setColumns] = useState<{ column: string | null; fromList: boolean }>();

  // The new row has opened on its name by now; a later remount of it must not do so again.
  useEffect(() => {
    if (fresh) setFresh(undefined);
  }, [fresh]);

  const add = () =>
    void actions.add((id) => {
      setFresh(id);
      setMade((all) => [...all, id]);
      if (phone) setOpen(id);
    });

  return (
    <section className="tasks" aria-busy={tasks === null && !loadError}>
      <PageHeader title="Task" action={tasks === null ? undefined : { label: "New", onClick: add }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách task, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}

      {/* Adding a column, and bringing a hidden one back, has no heading to press. */}
      {tasks !== null && (
        <div className="column-open">
          <Button onClick={() => setColumns({ column: null, fromList: true })}>Cột</Button>
        </div>
      )}

      {tasks !== null && tasks.length > 0 && (
        <TagFilter tags={tagOptions} picked={filter} defaults={known(actions.defaultTags)} onPick={setPickedTags} onSaveDefault={actions.saveDefaultTags} />
      )}

      {tasks === null || shown === null ? (
        !loadError && <Skeleton />
      ) : tasks.length === 0 ? (
        <EmptyState message="Chưa có task nào. Tạo task đầu tiên của bạn." action={{ label: "New", onClick: add }} />
      ) : shown.length === 0 ? (
        <EmptyState message="Không có task nào có tag đã chọn." action={{ label: "Xem tất cả", onClick: () => setPickedTags([]) }} />
      ) : phone ? (
        <TaskCards tasks={shown} options={options} hidden={actions.hidden} onOpen={setOpen} />
      ) : (
        <TaskTable actions={actions} tasks={shown} fresh={fresh} onColumn={(column) => setColumns({ column, fromList: false })} />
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
        <Dialog title="Sửa task" onClose={closeTask}>
          <TaskForm task={opened} actions={actions} onClose={closeTask} />
        </Dialog>
      )}
    </section>
  );
}
