import { useEffect, useMemo, useRef, useState } from "react";
import { useIsPhone } from "../../shared/hooks/useIsPhone";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { Button, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { AdvancedFilter } from "./components/AdvancedFilter";
import type { Task } from "./api";
import { ColumnDialog } from "./components/ColumnDialog";
import { Pager } from "./components/Pager";
import { TagFilter } from "./components/TagFilter";
import { TaskCards } from "./components/TaskCards";
import { TaskForm } from "./components/TaskForm";
import { TaskTable } from "./components/TaskTable";
import { activeCount, type Criteria, DEFAULT_PAGE_SIZE, defaultOrder, EMPTY, matches, nowInVietnam, type Sort, sortBy } from "./filtering";
import { type TaskScope, useTasks } from "./useTasks";
import "./tasks.css";

/**
 * `openId` is a task to show straight away, as asked for from elsewhere in the app. `dataVersion` goes up when
 * data was changed from outside the page. With a `projectId` only that project's tasks are shown, and new ones
 * belong to it.
 */
export function TasksPage({ openId, dataVersion = 0, loadLinks, projectId }: { openId?: string; dataVersion?: number } & TaskScope = {}) {
  const actions = useTasks({ loadLinks, projectId });
  const { tasks, options, loadError, notice, reload } = actions;
  const phone = useIsPhone();
  const [fresh, setFresh] = useState<string>();
  const [open, setOpen] = useState<string>();
  // Until the owner picks, the page is filtered by the default tags; tags deleted since then no longer count.
  // Inside a project the default tags do not apply: they would hide its tasks.
  const [pickedTags, setPickedTags] = useState<string[] | undefined>(projectId ? [] : undefined);
  const tagOptions = options.filter((o) => o.property === "tags");
  const known = (ids: string[]) => ids.filter((id) => tagOptions.some((o) => o.id === id));
  const filter = known(pickedTags ?? actions.defaultTags);
  // A task made while filtered has no tags yet; it stays in view, on top, instead of vanishing under the owner's hands.
  const [made, setMade] = useState<string[]>([]);
  const [criteria, setCriteria] = useState<Criteria>(EMPTY);
  const [sort, setSort] = useState<Sort>();
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(DEFAULT_PAGE_SIZE);
  const [advanced, setAdvanced] = useState(false);
  const now = nowInVietnam();
  const filterKey = filter.join(",");
  // Filtered, then sorted (overdue and not done first unless a column is chosen), then cut into pages.
  const visible = useMemo(() => {
    if (!tasks) return null;
    const inView = (t: Task) => made.includes(t.id);
    const scoped = projectId ? tasks.filter((t) => t.project === projectId) : tasks;
    const found = scoped.filter(
      (t) => inView(t) || ((filter.length === 0 || t.tags.some((id) => filter.includes(id))) && matches(t, criteria, actions.columns, options, now)),
    );
    const ordered = sort ? sortBy(found, sort, options, actions.columns) : defaultOrder(found, options, now);
    return [...ordered.filter(inView), ...ordered.filter((t) => !inView(t))];
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tasks, filterKey, criteria, sort, actions.options, actions.columns, now, made]);
  const total = (projectId ? tasks?.filter((t) => t.project === projectId) : tasks)?.length ?? 0;
  const pages = Math.max(1, Math.ceil((visible?.length ?? 0) / size));
  const current = Math.min(page, pages);
  const shown = visible && visible.slice((current - 1) * size, current * size);
  const narrowed = activeCount(criteria, filter);
  const clearFilters = () => {
    setCriteria(EMPTY);
    setPickedTags([]);
    setPage(1);
  };
  const changeCriteria = (next: Criteria) => {
    setCriteria(next);
    setPage(1);
  };
  const pickTags = (ids: string[]) => {
    setPickedTags(ids);
    setPage(1);
  };
  /** Not sorted, then ascending, then descending, then back to the default order. */
  const sortOn = (key: string) => {
    setSort((s) => (s?.key !== key ? { key, dir: "asc" } : s.dir === "asc" ? { key, dir: "desc" } : undefined));
    setPage(1);
  };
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
      setPage(1);
      if (phone) setOpen(id);
    });

  return (
    <section className="tasks" aria-busy={tasks === null && !loadError}>
      <PageHeader title="Task" sub={!!projectId} action={tasks === null ? undefined : { label: "New", onClick: add }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách task, hãy thử lại.</ErrorBanner>}
      {notice && <ErrorBanner>{notice}</ErrorBanner>}

      {/* Adding a column, and bringing a hidden one back, has no heading to press. */}
      {tasks !== null && (
        <div className="column-open">
          <Button onClick={() => setAdvanced(true)} aria-haspopup="dialog">
            {narrowed > 0 ? `Bộ lọc nâng cao (${narrowed})` : "Bộ lọc nâng cao"}
          </Button>
          <Button onClick={() => setColumns({ column: null, fromList: true })}>Cột</Button>
        </div>
      )}

      {tasks !== null && total > 0 && (
        <TagFilter tags={tagOptions} picked={filter} defaults={known(actions.defaultTags)} onPick={pickTags} onSaveDefault={actions.saveDefaultTags} />
      )}

      {tasks === null || shown === null ? (
        !loadError && <Skeleton />
      ) : total === 0 ? (
        <EmptyState message="Chưa có task nào. Tạo task đầu tiên của bạn." action={{ label: "New", onClick: add }} />
      ) : shown.length === 0 ? (
        <EmptyState message="Không có task nào khớp bộ lọc." action={{ label: "Xóa bộ lọc", onClick: clearFilters }} />
      ) : phone ? (
        <TaskCards tasks={shown} options={options} hidden={projectId ? [...actions.hidden, "project"] : actions.hidden} onOpen={setOpen} />
      ) : (
        <TaskTable actions={actions} tasks={shown} fresh={fresh} sort={sort} onSort={sortOn} onColumn={(column) => setColumns({ column, fromList: false })} />
      )}

      {shown !== null && visible && visible.length > 0 && (
        <Pager page={current} pages={pages} size={size} total={visible.length} onPage={setPage} onSize={(n) => { setSize(n); setPage(1); }} />
      )}

      {advanced && (
        <AdvancedFilter
          criteria={criteria}
          onChange={changeCriteria}
          tags={tagOptions}
          pickedTags={filter}
          onPickTags={pickTags}
          options={options}
          columns={actions.columns}
          linked={actions.linked}
          total={total}
          found={visible?.length ?? 0}
          onClose={() => setAdvanced(false)}
        />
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
