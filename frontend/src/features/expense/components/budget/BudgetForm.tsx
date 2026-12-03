import { type FormEvent, useState } from "react";
import { errorMessage } from "../../../../shared/api";
import { plainAmount } from "../../../../shared/lib/format";
import { FormActions, MoneyField } from "../../../../shared/ui";
import { type Budgets, type Category, clearBudget, setBudget } from "../../api";

export function BudgetForm({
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
  if (budgets.total) current.set("total", plainAmount(budgets.total.amount));
  budgets.categories.forEach((c) => current.set(c.categoryId as string, plainAmount(c.amount)));

  // Archived categories only appear while they still carry a budget.
  const rows = categories.filter((c) => !c.archived || current.has(c.id));
  const [values, setValues] = useState<Record<string, string>>(() => Object.fromEntries(current));
  const [error, setError] = useState<{ scope: string; message: string } | null>(null);
  const [sending, setSending] = useState(false);

  /** Saves only what changed, one by one, and stops at the first refusal. */
  async function submit(ev: FormEvent) {
    ev.preventDefault();
    setSending(true);
    setError(null);
    let changed = false;
    for (const scope of ["total", ...rows.map((c) => c.id)]) {
      const next = (values[scope] ?? "").trim();
      if (next === (current.get(scope) ?? "")) continue;
      try {
        const categoryId = scope === "total" ? null : scope;
        if (next === "") await clearBudget(budgets.month, categoryId);
        else await setBudget(budgets.month, categoryId, next);
        changed = true;
      } catch (err) {
        setError({ scope, message: errorMessage(err, "Không lưu được, hãy thử lại.") });
        setSending(false);
        if (changed) await onPartial();
        return;
      }
    }
    setSending(false);
    await onSaved();
  }

  const fields = [{ scope: "total", label: "Ngân sách cả tháng" }, ...rows.map((c) => ({ scope: c.id, label: `Ngân sách ${c.name}` }))];

  return (
    <form onSubmit={submit} aria-label="Đặt ngân sách">
      <p className="hint">Mức áp dụng từ tháng này trở đi. Để trống là không đặt (hoặc bỏ mức đã đặt).</p>
      {fields.map(({ scope, label }, i) => (
        <MoneyField
          key={scope}
          label={label}
          autoFocusInDialog={i === 0}
          value={values[scope] ?? ""}
          onValueChange={(value) => setValues({ ...values, [scope]: value })}
          error={error?.scope === scope ? error.message : undefined}
        />
      ))}
      <FormActions onCancel={onCancel} submitLabel="Lưu ngân sách" sending={sending} />
    </form>
  );
}
