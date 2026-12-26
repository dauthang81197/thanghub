import type { ProjectTasks } from "../features/projects";
import { listTaskLinks } from "../features/projects";
import { createGoalTask, listProjectTasks, TasksPage } from "../features/tasks";

/** The task feature as the project page needs it; neither feature knows the other. */
export const projectTasks = (dataVersion: number): ProjectTasks => ({
  list: listProjectTasks,
  add: createGoalTask,
  page: (projectId, openId) => <TasksPage projectId={projectId} openId={openId} loadLinks={listTaskLinks} dataVersion={dataVersion} />,
});
