import { jsonInit, requestJson } from "../../../shared/api";

export type Due = { name: string; amount: string; dueOn: string | null; paid: boolean };

/** The assumptions, every figure as the person types it. */
export type Plan = {
  salary: string;
  rent: string;
  savingPercent: string;
  dailySpend: string;
  payday: string;
  balanceDate: string;
  totalMoney: string;
  savingsBalance: string;
  emergencyRent: string;
  emergencyLiving: string;
  emergencyMonths: string;
  emergencyTight: string;
  emergencyBonus: string;
  emergencyTetSpend: string;
  forecastFrom: string;
  tetDate: string;
  tetBonus: string;
  tetBudget: string;
  notes: string | null;
  excludedCategoryIds: string[];
  dues: Due[];
};

export type PlanToday = {
  from: string;
  to: string;
  days: number;
  elapsed: number;
  spentToday: string;
  usual: string;
  cap: string;
  status: "ok" | "above_usual" | "over_cap";
  spent: string;
  average: string;
  projected: string;
  max: string;
  overPace: boolean;
  /** How far the projection is from the most the period allows. */
  difference: string;
  /** What each remaining day may take; null on the last day of the period. */
  needed: string | null;
};
export type Spendable = {
  asOf: string;
  nextPayday: string;
  totalMoney: string;
  savings: string;
  owed: string;
  amount: string;
  days: number;
  perDay: string;
  outdated: boolean;
};
export type Period = {
  from: string | null;
  to: string | null;
  days: number;
  income: string;
  rent: string;
  saving: string;
  expected: string;
  left: string;
  actual: string | null;
  actualLeft: string | null;
  difference: string | null;
};
export type Tet = { payday: string; salary: string; bonus: string; budget: string; left: string; gathered: string };
export type Milestone = {
  date: string;
  transfer: string;
  bonus: string;
  tetSpend: string;
  withBonus: string;
  withBonusMonths: string | null;
  withBonusPercent: string | null;
  withBonusReached: boolean;
  without: string;
  withoutMonths: string | null;
  withoutReached: boolean;
};
export type Emergency = {
  essential: string;
  target: string;
  minimum: string;
  savings: string;
  transfer: string;
  gap: string;
  months: string | null;
  percent: string | null;
  reachedWithBonus: string | null;
  reachedWithout: string | null;
  milestones: Milestone[];
};
export type PlanOverview = { today: PlanToday; spendable: Spendable; forecast: { periods: Period[]; total: Period; tet: Tet }; emergency: Emergency };
/** Both null until a plan is saved. */
export type PlanResponse = { plan: Plan | null; overview: PlanOverview | null };

/** The money there is today: the recorded balance moved on by what was recorded after its day. */
export type Balance = { asOf: string; since: string; recorded: string; income: string; expense: string; total: string; savings: string; free: string };

/** What was found in a workbook, keyed like the plan, and the labels that were not. */
export type PlanFound = { values: Partial<Record<Exclude<keyof Plan, "excludedCategoryIds" | "dues">, string>>; missing: string[] };

const url = "/api/v1/expense/plan";

export const getPlan = () => requestJson<PlanResponse>(url);
export const getBalance = () => requestJson<{ balance: Balance | null }>(`${url}/balance`);
export const savePlan = (plan: Plan) => requestJson<PlanResponse>(url, jsonInit("PUT", plan));
/** Reads only; nothing is written until the plan is saved. */
export function readPlanWorkbook(file: File) {
  const body = new FormData();
  body.append("file", file);
  return requestJson<PlanFound>(`${url}/read`, { method: "POST", body });
}
