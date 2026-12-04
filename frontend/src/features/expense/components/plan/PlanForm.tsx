import { type FormEvent, useRef, useState } from "react";
import { useSubmit } from "../../../../shared/hooks/useSubmit";
import { Button, CheckField, FormActions, FormError, MoneyField, TextField } from "../../../../shared/ui";
import type { Category, Due, Plan, PlanFound } from "../../api";
import { WorkbookButton } from "./WorkbookButton";

type Key = Exclude<keyof Plan, "excludedCategoryIds" | "dues" | "notes">;
type FieldSpec = { key: Key; label: string; type: "money" | "date" | "number"; hint?: string };

const GROUPS: { title: string; fields: FieldSpec[] }[] = [
  {
    title: "Mỗi kỳ lương",
    fields: [
      { key: "salary", label: "Lương mỗi kỳ", type: "money" },
      { key: "payday", label: "Ngày nhận lương trong tháng", type: "number", hint: "Từ 1 đến 28." },
      { key: "rent", label: "Tiền nhà", type: "money" },
      { key: "savingPercent", label: "Tỷ lệ tiết kiệm (%)", type: "number" },
      { key: "dailySpend", label: "Mức chi thường mỗi ngày", type: "money" },
    ],
  },
  {
    title: "Số dư đã ghi",
    fields: [
      { key: "balanceDate", label: "Ngày ghi số dư", type: "date" },
      { key: "totalMoney", label: "Tổng tiền trong tài khoản (gồm tiết kiệm)", type: "money" },
      { key: "savingsBalance", label: "Trong đó tiết kiệm", type: "money", hint: "Khoản gửi và rút ghi sau ngày này được cộng, trừ thêm." },
    ],
  },
  {
    title: "Quỹ dự phòng",
    fields: [
      { key: "emergencyRent", label: "Tiền nhà mỗi tháng", type: "money" },
      { key: "emergencyLiving", label: "Sinh hoạt tối thiểu mỗi tháng", type: "money" },
      { key: "emergencyMonths", label: "Số tháng cần dự phòng", type: "number" },
      { key: "emergencyTight", label: "Chi thiết yếu mỗi tháng khi siết", type: "money" },
      { key: "emergencyBonus", label: "Thưởng tháng 13 (cho quỹ)", type: "money" },
      { key: "emergencyTetSpend", label: "Chi Tết (cho quỹ)", type: "money" },
    ],
  },
  {
    title: "Dự báo đến Tết",
    fields: [
      { key: "forecastFrom", label: "Dự báo từ ngày", type: "date", hint: "Tính từ kỳ lương chứa ngày này." },
      { key: "tetDate", label: "Ngày mùng 1 Tết", type: "date" },
      { key: "tetBonus", label: "Thưởng Tết", type: "money" },
      { key: "tetBudget", label: "Ngân sách chi Tết", type: "money" },
    ],
  },
];

type Row = Due & { key: number };

function blank(categories: Category[]): Plan {
  return {
    salary: "",
    rent: "",
    savingPercent: "",
    dailySpend: "",
    payday: "",
    balanceDate: "",
    totalMoney: "",
    savingsBalance: "",
    emergencyRent: "",
    emergencyLiving: "",
    emergencyMonths: "",
    emergencyTight: "",
    emergencyBonus: "0",
    emergencyTetSpend: "0",
    forecastFrom: "",
    tetDate: "",
    tetBonus: "0",
    tetBudget: "0",
    notes: null,
    // Rent is already taken out of what a period allows.
    excludedCategoryIds: categories.filter((c) => c.name.normalize("NFC").toLowerCase() === "tiền nhà").map((c) => c.id),
    dues: [],
  };
}

export function PlanForm({
  initial,
  found,
  categories,
  onSubmit,
  onCancel,
}: {
  initial: Plan | null;
  /** Read from a workbook before the form was opened. */
  found?: PlanFound;
  categories: Category[];
  onSubmit: (plan: Plan) => Promise<void>;
  onCancel: () => void;
}) {
  const [draft, setDraft] = useState<Plan>(() => ({ ...(initial ?? blank(categories)), ...found?.values }));
  const nextKey = useRef(draft.dues.length);
  const [dues, setDues] = useState<Row[]>(() => draft.dues.map((d, key) => ({ ...d, key })));
  const [missing, setMissing] = useState<string[] | null>(found?.missing ?? null);
  const form = useSubmit("Không lưu được, hãy thử lại.");
  const set = (key: keyof Plan, value: string) => setDraft((d) => ({ ...d, [key]: value }));
  const change = (key: number, over: Partial<Due>) => setDues((rows) => rows.map((r) => (r.key === key ? { ...r, ...over } : r)));
  const choices = categories.filter((c) => !c.archived || draft.excludedCategoryIds.includes(c.id));

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(() => onSubmit({ ...draft, dues: dues.map(({ key: _, ...due }) => ({ ...due, amount: due.amount.trim(), dueOn: due.dueOn || null })) }));
  }

  return (
    <form onSubmit={submit} aria-label="Giả định kế hoạch" className="plan-form">
      <WorkbookButton
        onFound={(f) => {
          setDraft((d) => ({ ...d, ...f.values }));
          setMissing(f.missing);
        }}
      />
      {missing && (
        <div role="status" className="hint">
          {missing.length === 0 ? (
            "Đã điền từ file. Xem lại rồi bấm Lưu."
          ) : (
            <>
              Đã điền những ô tìm thấy. Chưa đọc được:
              <ul>
                {missing.map((m) => (
                  <li key={m}>{m}</li>
                ))}
              </ul>
            </>
          )}
        </div>
      )}

      {GROUPS.map((group) => (
        <fieldset key={group.title} className="plan-group">
          <legend>{group.title}</legend>
          {group.fields.map((f) => {
            const props = { label: f.label, hint: f.hint, value: draft[f.key], onValueChange: (v: string) => set(f.key, v), error: form.errorFor(f.key) };
            return f.type === "money" ? (
              <MoneyField key={f.key} {...props} />
            ) : (
              <TextField key={f.key} {...props} type={f.type === "date" ? "date" : "text"} inputMode={f.type === "number" ? "decimal" : undefined} />
            );
          })}
        </fieldset>
      ))}

      <fieldset className="plan-group">
        <legend>Khoản phải trả</legend>
        {dues.map((d, i) => (
          <div className="due-row" key={d.key} role="group" aria-label={`Khoản phải trả ${i + 1}`}>
            <TextField label="Tên khoản" value={d.name} onValueChange={(name) => change(d.key, { name })} />
            <MoneyField label="Số tiền" value={d.amount} onValueChange={(amount) => change(d.key, { amount })} />
            <TextField label="Hạn" type="date" value={d.dueOn ?? ""} onValueChange={(dueOn) => change(d.key, { dueOn })} />
            <CheckField label="Đã trả" checked={d.paid} onCheckedChange={(paid) => change(d.key, { paid })} />
            <Button variant="ghost" aria-label={`Bỏ khoản phải trả ${i + 1}`} onClick={() => setDues((rows) => rows.filter((r) => r.key !== d.key))}>
              Bỏ
            </Button>
          </div>
        ))}
        <FormError message={form.errorFor("dues")} />
        <Button onClick={() => setDues((rows) => [...rows, { key: nextKey.current++, name: "", amount: "", dueOn: null, paid: false }])}>
          Thêm khoản phải trả
        </Button>
      </fieldset>

      <fieldset className="plan-group">
        <legend>Không tính vào chi sinh hoạt</legend>
        <p className="hint">Chọn những danh mục đã trừ sẵn khỏi lương, như tiền nhà.</p>
        <div className="plan-checks">
          {choices.map((c) => (
            <CheckField
              key={c.id}
              label={c.name}
              checked={draft.excludedCategoryIds.includes(c.id)}
              onCheckedChange={(on) =>
                setDraft((d) => ({ ...d, excludedCategoryIds: on ? [...d.excludedCategoryIds, c.id] : d.excludedCategoryIds.filter((id) => id !== c.id) }))
              }
            />
          ))}
        </div>
        <FormError message={form.errorFor("excludedCategoryIds")} />
      </fieldset>

      <TextField label="Ghi chú quy tắc" rows={4} value={draft.notes ?? ""} onValueChange={(v) => set("notes", v)} error={form.errorFor("notes")} />

      <FormError message={form.error ? (form.error.field ? `Chưa lưu: ${form.error.message}` : form.error.message) : undefined} />
      <FormActions onCancel={onCancel} submitLabel="Lưu" sending={form.sending} />
    </form>
  );
}
