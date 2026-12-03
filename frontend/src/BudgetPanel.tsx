import { type FormEvent, useState } from "react";
import AmountDialog from "./AmountDialog";
import AmountPreview from "./AmountPreview";
import Dialog from "./Dialog";
import {
  type BudgetAlert,
  type Budgets,
  type BudgetUsage,
  type Category,
  FieldError,
  clearBudget,
  clearIncomeGoal,
  dismissAlert,
  setBudget,
  setIncomeGoal,
} from "./expenseApi";

const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
const money = (amount: string) => `${vnd.format(Number(amount))} ₫`;
const plain = (amount: string) => amount.replace(/\.00$/, "");

/** Warnings that a budget is about to be, or has been, used up. Words carry the meaning, colour only helps. */
export function BudgetAlerts({
  budgets,
  onChanged,
  onAdd,
}: {
  budgets: Budgets;
  onChanged: () => Promise<void>;
  onAdd: () => void;
}) {
  const [error, setError] = useState(false);
  const reminder = budgets.reminder ?? null;
  if (budgets.alerts.length === 0 && !error && !reminder) return null;

  async function hide(alert: BudgetAlert) {
    try {
      await dismissAlert(budgets.month, alert.scope, alert.level);
      setError(false);
      await onChanged();
    } catch {
      setError(true);
    }
  }

  return (
    <div className="alerts" role="status" aria-label="Cảnh báo ngân sách">
      {budgets.alerts.map((a) => {
        if (a.level === "unusual") {
          return (
            <div key={`${a.scope}-${a.level}`} className="alert unusual">
              <span>
                <strong>{a.name} cao bất thường</strong>: {money(a.spent)}, thường khoảng {money(a.amount)}
              </span>
              <button type="button" className="btn ghost" aria-label={`Ẩn cảnh báo ${a.name} cao bất thường`} onClick={() => void hide(a)}>
                Ẩn
              </button>
            </div>
          );
        }
        const what = a.scope === "total" ? "ngân sách cả tháng" : `ngân sách ${a.name}`;
        const over = Number(a.spent) - Number(a.amount);
        return (
          <div key={`${a.scope}-${a.level}`} className={`alert ${a.level}`}>
            <span>
              <strong>{a.level === "over" ? "Vượt" : "Sắp chạm"}</strong> {what}: đã chi {money(a.spent)} / {money(a.amount)} ({a.percent}%)
              {a.level === "over" && over > 0 ? `, vượt ${money(String(over))}` : ""}
            </span>
            <button type="button" className="btn ghost" aria-label={`Ẩn cảnh báo ${what}`} onClick={() => void hide(a)}>
              Ẩn
            </button>
          </div>
        );
      })}
      {error && <p className="err">Không ẩn được cảnh báo, hãy thử lại.</p>}
      {reminder && (
        <div className="alert remind">
          <span>Bạn chưa ghi khoản nào trong {reminder.days} ngày.</span>
          <button type="button" className="btn" onClick={onAdd}>
            Thêm khoản
          </button>
        </div>
      )}
    </div>
  );
}

function Usage({ usage, label }: { usage: BudgetUsage; label?: string }) {
  const over = Number(usage.remaining) < 0;
  const state = over ? "expense" : usage.percent >= 80 ? "warn" : "income";
  return (
    <li>
      <div className="row">
        <span>
          {label ?? usage.name}
          {usage.archived && <span className="badge archived">Đã lưu trữ</span>}
        </span>
        <span className="money">
          {money(usage.spent)} / {money(usage.amount)} <span className="pct">{usage.percent}%</span>
        </span>
      </div>
      <div className="track" aria-hidden="true">
        <div className={`fill ${state}`} style={{ width: `${Math.min(usage.percent, 100)}%` }} />
      </div>
      <p className="hint">
        {over ? `Vượt ${money(String(-Number(usage.remaining)))}` : `Còn lại ${money(usage.remaining)}`}
      </p>
    </li>
  );
}

/** The month's budgets with how much of each is used, and the dialog to set them. */
export function BudgetCard({
  budgets,
  categories,
  onChanged,
}: {
  budgets: Budgets;
  categories: Category[];
  onChanged: () => Promise<void>;
}) {
  const [open, setOpen] = useState(false);
  const [year, mm] = budgets.month.split("-");
  const has = budgets.total !== null || budgets.categories.length > 0;
  const forecast = budgets.forecast ?? null;

  return (
    <div className="card budgets">
      <div className="row">
        <h3>Ngân sách</h3>
        <button type="button" className="btn" onClick={() => setOpen(true)}>
          {has ? "Sửa ngân sách" : "Đặt ngân sách"}
        </button>
      </div>
      {forecast && (
        <p className="forecast">
          Dự báo chi cuối tháng: <strong className="money">{money(forecast.amount)}</strong>
          {forecast.overBudget && (
            <span className="over"> · Dự báo vượt ngân sách {money(forecast.overBudget)}</span>
          )}
        </p>
      )}
      {has ? (
        <ul aria-label="Mức dùng ngân sách" className="cats">
          {budgets.total && <Usage usage={budgets.total} label="Cả tháng" />}
          {budgets.categories.map((c) => (
            <Usage key={c.categoryId} usage={c} />
          ))}
        </ul>
      ) : (
        <p className="muted">Chưa đặt ngân sách. Đặt một mức để được báo khi sắp chạm hoặc vượt.</p>
      )}
      {open && (
        <Dialog title={`Ngân sách tháng ${Number(mm)}/${year}`} onClose={() => setOpen(false)}>
          <BudgetForm
            budgets={budgets}
            categories={categories}
            onCancel={() => setOpen(false)}
            onSaved={async () => {
              setOpen(false);
              await onChanged();
            }}
            onPartial={onChanged}
          />
        </Dialog>
      )}
    </div>
  );
}

function BudgetForm({
  budgets,
  categories,
  onCancel,
  onSaved,
  onPartial,
}: {
  budgets: Budgets;
  categories: Category[];
  onCancel: () => void;
  onSaved: () => Promise<void>;
  onPartial: () => Promise<void>;
}) {
  const current = new Map<string, string>();
  if (budgets.total) current.set("total", plain(budgets.total.amount));
  budgets.categories.forEach((c) => current.set(c.categoryId as string, plain(c.amount)));

  // Archived categories only appear while they still carry a budget.
  const rows = categories.filter((c) => !c.archived || current.has(c.id));
  const [values, setValues] = useState<Record<string, string>>(() => Object.fromEntries(current));
  const [error, setError] = useState<{ scope: string; message: string } | null>(null);
  const [sending, setSending] = useState(false);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    setSending(true);
    setError(null);
    const scopes = ["total", ...rows.map((c) => c.id)];
    let changed = false;
    for (const scope of scopes) {
      const next = (values[scope] ?? "").trim();
      const before = current.get(scope) ?? "";
      if (next === before) continue;
      try {
        const categoryId = scope === "total" ? null : scope;
        if (next === "") await clearBudget(budgets.month, categoryId);
        else await setBudget(budgets.month, categoryId, next);
        changed = true;
      } catch (err) {
        setError({ scope, message: err instanceof FieldError ? err.message : "Không lưu được, hãy thử lại." });
        setSending(false);
        if (changed) await onPartial();
        return;
      }
    }
    setSending(false);
    await onSaved();
  }

  const input = (scope: string, label: string, first = false) => (
    <div className="field" key={scope}>
      <label htmlFor={`budget-${scope}`}>{label}</label>
      <input
        id={`budget-${scope}`}
        className="input money"
        inputMode="decimal"
        autoComplete="off"
        data-autofocus={first ? true : undefined}
        value={values[scope] ?? ""}
        aria-invalid={error?.scope === scope ? true : undefined}
        onChange={(e) => setValues({ ...values, [scope]: e.target.value })}
      />
      <AmountPreview value={values[scope] ?? ""} />
      {error?.scope === scope && (
        <p role="alert" className="err">
          {error.message}
        </p>
      )}
    </div>
  );

  return (
    <form onSubmit={submit} aria-label="Đặt ngân sách">
      <p className="hint">Mức áp dụng từ tháng này trở đi. Để trống là không đặt (hoặc bỏ mức đã đặt).</p>
      {input("total", "Ngân sách cả tháng", true)}
      {rows.map((c) => input(c.id, `Ngân sách ${c.name}`))}
      <div className="foot">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Hủy
        </button>
        <button type="submit" className="btn primary" disabled={sending}>
          Lưu ngân sách
        </button>
      </div>
    </form>
  );
}

/** Wanted income for the month and how much has come in. Income is green, never mixed up with spending. */
export function IncomeGoalCard({ budgets, onChanged }: { budgets: Budgets; onChanged: () => Promise<void> }) {
  const [open, setOpen] = useState(false);
  const goal = budgets.income ?? null;
  return (
    <div className="card income-goal">
      <div className="row">
        <h3>Mục tiêu thu nhập</h3>
        <button type="button" className="btn" onClick={() => setOpen(true)}>
          {goal ? "Sửa mục tiêu thu" : "Đặt mục tiêu thu"}
        </button>
      </div>
      {goal ? (
        <>
          <p className="money">
            Thu <span className="income">{money(goal.earned)}</span> / {money(goal.amount)} ({goal.percent}%)
            {Number(goal.remaining) > 0 ? ` · còn thiếu ${money(goal.remaining)}` : " · Đạt mục tiêu"}
          </p>
          <div className="track" aria-hidden="true">
            <div className="fill income" style={{ width: `${Math.min(goal.percent, 100)}%` }} />
          </div>
        </>
      ) : (
        <p className="muted">Chưa đặt mục tiêu thu. Đặt mức thu mong muốn cho tháng để xem tiến độ.</p>
      )}
      {open && (
        <AmountDialog
          title="Mục tiêu thu nhập"
          label="Mức thu mong muốn"
          initial={goal ? plain(goal.amount) : ""}
          hint="Áp dụng từ tháng này trở đi. Để trống là bỏ mục tiêu."
          submitLabel="Lưu"
          onClose={() => setOpen(false)}
          onSubmit={async (amount) => {
            if (amount === "") await clearIncomeGoal(budgets.month);
            else await setIncomeGoal(budgets.month, amount);
            await onChanged();
          }}
        />
      )}
    </div>
  );
}
