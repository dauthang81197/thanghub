import { requestJson } from "../../../shared/api";

/** Goals are shown here and changed through the assistant. */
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

export const listGoals = () => requestJson<Goal[]>("/api/v1/expense/goals");
