import { Button, CheckField, Dialog, TextField } from "../../../shared/ui";
import type { Column, Option } from "../api";
import { type Criteria, type CustomCriterion, EMPTY, EMPTY_CUSTOM, NONE } from "../filtering";
import { valuesOf } from "../labels";
import { LINK_NAMES, type LinkKey } from "../links";

/** Chips to switch values on and off; `none` adds a chip for the cells left empty. */
function Chips({ label, options, picked, onPick, none }: { label: string; options: Option[]; picked: string[]; onPick: (ids: string[]) => void; none?: boolean }) {
  const toggle = (id: string) => onPick(picked.includes(id) ? picked.filter((x) => x !== id) : [...picked, id]);
  const all = [...options.map((o) => ({ id: o.id, name: o.name, color: o.color })), ...(none ? [{ id: NONE, name: "Chưa đặt", color: "gray" }] : [])];
  return (
    <fieldset className="filter-group">
      <legend>{label}</legend>
      <div className="tag-filter">
        {all.length === 0 && <span className="filter-empty">Chưa có giá trị nào</span>}
        {all.map((o) => (
          <button key={o.id} type="button" className={`tag-chip opt-${o.color}`} aria-pressed={picked.includes(o.id)} onClick={() => toggle(o.id)}>
            {o.name}
          </button>
        ))}
      </div>
    </fieldset>
  );
}

function Range({ label, from, to, onChange, type = "date" }: { label: string; from: string; to: string; onChange: (from: string, to: string) => void; type?: "date" | "text" }) {
  return (
    <fieldset className="filter-group">
      <legend>{label}</legend>
      <div className="filter-range">
        <TextField label="Từ" type={type} value={from} onValueChange={(v) => onChange(v, to)} aria-label={`${label} từ`} />
        <TextField label="Đến" type={type} value={to} onValueChange={(v) => onChange(from, v)} aria-label={`${label} đến`} />
      </div>
    </fieldset>
  );
}

/** The panel of every criterion of the table. Each control narrows the list at once; nothing waits for a button. */
export function AdvancedFilter({
  criteria,
  onChange,
  tags,
  pickedTags,
  onPickTags,
  options,
  columns,
  linked,
  total,
  found,
  onClose,
}: {
  criteria: Criteria;
  onChange: (next: Criteria) => void;
  tags: Option[];
  pickedTags: string[];
  onPickTags: (ids: string[]) => void;
  options: Option[];
  columns: Column[];
  linked: LinkKey[];
  total: number;
  found: number;
  onClose: () => void;
}) {
  const set = (patch: Partial<Criteria>) => onChange({ ...criteria, ...patch });
  const custom = (column: Column) => criteria.custom[column.id] ?? EMPTY_CUSTOM;
  const setCustom = (column: Column, patch: Partial<CustomCriterion>) =>
    set({ custom: { ...criteria.custom, [column.id]: { ...custom(column), ...patch } } });

  return (
    <Dialog title="Bộ lọc nâng cao" onClose={onClose} unsaved={() => false}>
      <div className="advanced-filter">
        <p className="filter-found" role="status">
          Có {found} / {total} task
        </p>
        <div className="filter-quick">
          <CheckField label="Chưa thực hiện (chưa xong)" checked={criteria.open} onCheckedChange={(open) => set({ open })} />
          <CheckField label="Quá hạn" checked={criteria.overdue} onCheckedChange={(overdue) => set({ overdue })} />
        </div>
        <TextField label="Task name chứa" value={criteria.title} onValueChange={(title) => set({ title })} />
        <Chips label="Status" options={valuesOf(options, "status")} picked={criteria.status} onPick={(status) => set({ status })} />
        <Chips label="Tags" options={tags} picked={pickedTags} onPick={onPickTags} />
        {linked.map((key) => (
          <Chips key={key} label={LINK_NAMES[key]} none options={valuesOf(options, key)} picked={criteria[key] ?? []} onPick={(ids) => set({ [key]: ids })} />
        ))}
        <Range label="Start date" from={criteria.startFrom} to={criteria.startTo} onChange={(startFrom, startTo) => set({ startFrom, startTo })} />
        <Range label="Due date" from={criteria.dueFrom} to={criteria.dueTo} onChange={(dueFrom, dueTo) => set({ dueFrom, dueTo })} />
        <Chips label="Priority" none options={valuesOf(options, "priority")} picked={criteria.priority} onPick={(priority) => set({ priority })} />
        <Chips label="Task type" none options={valuesOf(options, "type")} picked={criteria.type} onPick={(type) => set({ type })} />
        <TextField label="Description chứa" value={criteria.description} onValueChange={(description) => set({ description })} />
        <Chips label="Effort level" none options={valuesOf(options, "effort")} picked={criteria.effort} onPick={(effort) => set({ effort })} />

        {columns.map((c) => {
          const value = custom(c);
          switch (c.kind) {
            case "text":
            case "link":
              return <TextField key={c.id} label={`${c.name} chứa`} value={value.text} onValueChange={(text) => setCustom(c, { text })} />;
            case "select":
            case "multi":
              return <Chips key={c.id} label={c.name} none options={valuesOf(options, c.id)} picked={value.choices} onPick={(choices) => setCustom(c, { choices })} />;
            case "checkbox":
              return (
                <fieldset key={c.id} className="filter-group">
                  <legend>{c.name}</legend>
                  <div className="tag-filter">
                    {(["", "yes", "no"] as const).map((v) => (
                      <button key={v} type="button" className="tag-chip" aria-pressed={value.checked === v} onClick={() => setCustom(c, { checked: v })}>
                        {v === "" ? "Tất cả" : v === "yes" ? "Đã chọn" : "Chưa chọn"}
                      </button>
                    ))}
                  </div>
                </fieldset>
              );
            default:
              return (
                <Range key={c.id} label={c.name} type={c.kind === "date" ? "date" : "text"} from={value.from} to={value.to} onChange={(from, to) => setCustom(c, { from, to })} />
              );
          }
        })}

        <div className="filter-actions">
          <Button onClick={() => { onChange(EMPTY); onPickTags([]); }}>Xóa bộ lọc</Button>
          <Button variant="primary" onClick={onClose}>Xong</Button>
        </div>
      </div>
    </Dialog>
  );
}
