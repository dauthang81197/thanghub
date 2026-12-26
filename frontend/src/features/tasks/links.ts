import type { Option, Task } from "./api";

export type LinkKey = "project" | "goal" | "account";
export const LINK_KEYS: LinkKey[] = ["project", "goal", "account"];
export const LINK_NAMES: Record<LinkKey, string> = { project: "Dự án", goal: "Mục tiêu", account: "Tài khoản" };

/** What a task may be tied to; the app gives it, as it belongs to another part of the program. */
export type Links = {
  projects: { id: string; name: string }[];
  goals: { id: string; projectId: string; name: string }[];
  accounts: { id: string; projectId: string; name: string }[];
};

/** A choice of a linked column: an option that also knows its project. */
export type LinkOption = Option & { projectId: string };

/**
 * The linked things as choices of their columns, so showing, sorting and filtering work as for any other column.
 * Without `only`, a goal or account is told apart by the name of its project.
 */
export function linkOptions(links: Links, only?: string): LinkOption[] {
  const project = (id: string) => links.projects.find((p) => p.id === id)?.name ?? "";
  const option = (property: LinkKey, id: string, name: string, projectId: string, position: number): LinkOption => ({
    id, property, name, projectId, position, color: property === "project" ? "purple" : property === "goal" ? "blue" : "gray", done: false,
  });
  const within = (property: "goal" | "account", list: Links["goals"]) =>
    list
      .filter((x) => !only || x.projectId === only)
      .map((x, n) => option(property, x.id, only ? x.name : `${x.name} · ${project(x.projectId)}`, x.projectId, n));
  return [
    ...links.projects.map((p, n) => option("project", p.id, p.name, p.id, n)),
    ...within("goal", links.goals),
    ...within("account", links.accounts),
  ];
}

/** The goals or accounts a task may take: those of its project, or any while it has none. */
export const choosable = (options: Option[], property: "goal" | "account", project: Task["project"]) =>
  options.filter((o) => o.property === property && (!project || (o as LinkOption).projectId === project));
