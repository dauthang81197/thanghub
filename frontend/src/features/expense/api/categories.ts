import { jsonInit, requestJson } from "../../../shared/api";

export type Category = { id: string; name: string; archived: boolean };

const url = "/api/v1/categories";

export const listCategories = () => requestJson<Category[]>(url);
export const createCategory = (name: string) => requestJson<Category>(url, jsonInit("POST", { name }));
export const renameCategory = (id: string, name: string) => requestJson<Category>(`${url}/${id}`, jsonInit("PATCH", { name }));
export const setCategoryArchived = (id: string, archived: boolean) =>
  requestJson<Category>(`${url}/${id}/${archived ? "archive" : "unarchive"}`, { method: "POST" });
