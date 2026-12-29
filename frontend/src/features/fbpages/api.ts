import { jsonInit, requestJson, requestVoid } from "../../shared/api";

export type FbPage = { id: string; name: string; url: string | null; note: string | null; createdAt: string };

const base = "/api/v1/fbpage/pages";

export const listFbPages = () => requestJson<FbPage[]>(base);
/** Adds when there is no id, otherwise replaces every field. */
export const saveFbPage = (body: Partial<FbPage>, id?: string) => requestJson<FbPage>(id ? `${base}/${id}` : base, jsonInit(id ? "PUT" : "POST", body));
export const removeFbPage = (id: string) => requestVoid(`${base}/${id}`, { method: "DELETE" });
