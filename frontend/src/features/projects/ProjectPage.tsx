import { type ReactNode, useCallback, useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, EmptyState, ErrorBanner, NavTabs, PageHeader, Skeleton } from "../../shared/ui";
import { AccountTab } from "./AccountTab";
import { accounts, goals, listProjects, strategies } from "./api";
import type { ProjectData, ProjectTask } from "./data";
import { GoalTab } from "./GoalTab";
import { StrategyTab } from "./StrategyTab";
import "./projects.css";

const TABS = [
  { value: "tasks", label: "Task" },
  { value: "strategies", label: "Chiến lược" },
  { value: "goals", label: "Mục tiêu" },
  { value: "accounts", label: "Tài khoản" },
] as const;
type Tab = (typeof TABS)[number]["value"];

/** How this page reaches the tasks, which belong to another feature. */
export type ProjectTasks = {
  list: (projectId: string) => Promise<ProjectTask[]>;
  add: (projectId: string, goalId: string, title: string) => Promise<void>;
  /** The task table limited to the project. */
  page: (projectId: string, openId?: string) => ReactNode;
};

/** `/projects?project=<id>&tab=<tab>`; without a project, the list of them to choose from. */
export function ProjectPage({
  search,
  onGo,
  onConfigure,
  tasks,
  dataVersion,
}: {
  search: string;
  onGo: (query: string) => void;
  onConfigure: () => void;
  tasks: ProjectTasks;
  dataVersion: number;
}) {
  const query = new URLSearchParams(search);
  const projectId = query.get("project");
  const all = useResource(listProjects);
  useOnBump(dataVersion, () => void all.reload());
  const project = all.data?.find((p) => p.id === projectId);
  const failed = all.loadError && <ErrorBanner onRetry={() => void all.reload()}>Không tải được dự án, hãy thử lại.</ErrorBanner>;

  if (all.data === null) return <section className="projects">{failed || <Skeleton />}</section>;
  if (!project) {
    return (
      <section className="projects">
        <PageHeader title="Dự án" />
        {failed}
        {projectId && <ErrorBanner>Dự án này không còn nữa.</ErrorBanner>}
        {all.data.length === 0 ? (
          <EmptyState message="Chưa có dự án nào." action={{ label: "Tạo dự án", onClick: onConfigure }} />
        ) : (
          <>
            <ul className="prj-list">
              {all.data.map((p) => (
                <li key={p.id}>
                  <Button onClick={() => onGo(`?project=${p.id}`)}>{p.name}</Button>
                </li>
              ))}
            </ul>
            <Button variant="ghost" onClick={onConfigure}>
              Cấu hình dự án
            </Button>
          </>
        )}
      </section>
    );
  }

  const tab: Tab = TABS.find((t) => t.value === query.get("tab"))?.value ?? "tasks";
  const go = (next: Tab, extra = "") => onGo(`?project=${project.id}&tab=${next}${extra}`);

  return (
    <section className="projects">
      <PageHeader title={project.name} />
      {failed}
      {project.description && <p className="prj-text muted">{project.description}</p>}
      <NavTabs label="Mục của dự án" options={[...TABS]} value={tab} onChange={(next) => go(next)} />
      {tab === "tasks" ? (
        <div key={project.id}>{tasks.page(project.id, query.get("task") ?? undefined)}</div>
      ) : (
        <Sections key={project.id} projectId={project.id} tab={tab} go={go} tasks={tasks} dataVersion={dataVersion} />
      )}
    </section>
  );
}

function Sections({
  projectId,
  tab,
  go,
  tasks,
  dataVersion,
}: {
  projectId: string;
  tab: Exclude<Tab, "tasks">;
  go: (tab: Tab, extra?: string) => void;
  tasks: ProjectTasks;
  dataVersion: number;
}) {
  const [error, setError] = useState<string>();
  // The strategy a new goal was asked for from the strategy tab.
  const [forStrategy, setForStrategy] = useState<string>();
  const list = tasks.list;
  const load = useCallback(
    () => Promise.all([strategies.list(projectId), goals.list(projectId), accounts.list(projectId), list(projectId)]),
    [projectId, list],
  );
  const { data, loadError, reload } = useResource(load);
  useOnBump(dataVersion, () => void reload());

  if (data === null) {
    return loadError ? <ErrorBanner onRetry={() => void reload()}>Không tải được dữ liệu, hãy thử lại.</ErrorBanner> : <Skeleton />;
  }
  const all: ProjectData = {
    projectId,
    strategies: data[0],
    goals: data[1],
    accounts: data[2],
    tasks: data[3],
    reload: async () => {
      setError(undefined);
      await reload();
    },
    fail: setError,
  };
  const openTask = (id: string) => go("tasks", `&task=${encodeURIComponent(id)}`);

  return (
    <>
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải lại được dữ liệu, hãy thử lại.</ErrorBanner>}
      {error && <ErrorBanner>{error}</ErrorBanner>}
      {tab === "strategies" && (
        <StrategyTab
          data={all}
          onGoals={(strategy) => {
            setForStrategy(strategy);
            go("goals");
          }}
        />
      )}
      {tab === "goals" && (
        <GoalTab
          data={all}
          forStrategy={forStrategy}
          onDialogClosed={() => setForStrategy(undefined)}
          onAddTask={(goal, title) => tasks.add(projectId, goal, title)}
          onOpenTask={openTask}
        />
      )}
      {tab === "accounts" && <AccountTab data={all} onOpenTask={openTask} />}
    </>
  );
}
