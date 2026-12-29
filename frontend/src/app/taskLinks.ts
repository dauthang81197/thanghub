import { listFbPages } from "../features/fbpages";
import { listTaskLinks as listProjectLinks } from "../features/projects";
import type { Links } from "../features/tasks";

/** Everything a task may be tied to, gathered from the features that own it. */
export async function listTaskLinks(): Promise<Links> {
  const [projects, pages] = await Promise.all([listProjectLinks(), listFbPages()]);
  return { ...projects, fbPages: pages.map(({ id, name }) => ({ id, name })) };
}
