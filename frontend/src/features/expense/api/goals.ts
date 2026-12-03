import { jsonInit, requestJson, requestVoid } from "../../../shared/api";

export type Deposit = { id: string; amount: string; createdAt: string };
export type Goal = {
  id: string;
  name: string;
  target: string;
  deadline: string | null;
  saved: string;
  remaining: string;
  percent: number;
  completed: boolean;
  deposits: Deposit[];
};
export type GoalDraft = { name: string; target: string; deadline: string };

const url = "/api/v1/expense/goals";
const body = (g: GoalDraft) => ({ name: g.name, target: g.target, deadline: g.deadline || undefined });
const depositsUrl = (goalId: string) => `${url}/${goalId}/deposits`;

export const listGoals = () => requestJson<Goal[]>(url);
export const createGoal = (draft: GoalDraft) => requestJson<Goal>(url, jsonInit("POST", body(draft)));
export const updateGoal = (id: string, draft: GoalDraft) => requestJson<Goal>(`${url}/${id}`, jsonInit("PUT", body(draft)));
export const deleteGoal = (id: string) => requestVoid(`${url}/${id}`, { method: "DELETE" });
export const addDeposit = (goalId: string, amount: string) => requestJson<Goal>(depositsUrl(goalId), jsonInit("POST", { amount }));
export const updateDeposit = (goalId: string, id: string, amount: string) =>
  requestJson<Goal>(`${depositsUrl(goalId)}/${id}`, jsonInit("PUT", { amount }));
export const deleteDeposit = (goalId: string, id: string) => requestJson<Goal>(`${depositsUrl(goalId)}/${id}`, { method: "DELETE" });
