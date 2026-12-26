import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type Project = { id: string; name: string; description: string | null; createdAt: string };
export type Strategy = { id: string; projectId: string; title: string; description: string | null };
export type Goal = { id: string; projectId: string; strategyId: string | null; title: string; description: string | null; dueDate: string | null };
export type Account = { id: string; projectId: string; name: string; url: string | null; username: string | null; password: string | null; note: string | null };

/** The four kinds of thing, each with the same four calls. */
function resource<T extends { id: string }>(name: string) {
  const base = `/api/v1/project/${name}`;
  return {
    list: (projectId?: string) => requestJson<T[]>(projectId ? `${base}?project=${encodeURIComponent(projectId)}` : base),
    /** Adds when there is no id, otherwise replaces every field. */
    save: (body: Partial<T>, id?: string) => requestJson<T>(id ? `${base}/${id}` : base, jsonInit(id ? "PUT" : "POST", body)),
    remove: (id: string) => requestVoid(`${base}/${id}`, { method: "DELETE" }),
  };
}

export const projects = resource<Project>("projects");
export const strategies = resource<Strategy>("strategies");
export const goals = resource<Goal>("goals");
export const accounts = resource<Account>("accounts");

export const listProjects = () => projects.list();

/** Everything a task may be tied to. */
export async function listTaskLinks() {
  const [all, allGoals, allAccounts] = await Promise.all([projects.list(), goals.list(), accounts.list()]);
  return {
    projects: all.map(({ id, name }) => ({ id, name })),
    goals: allGoals.map((g) => ({ id: g.id, projectId: g.projectId, name: g.title })),
    accounts: allAccounts.map((a) => ({ id: a.id, projectId: a.projectId, name: a.name })),
  };
}
