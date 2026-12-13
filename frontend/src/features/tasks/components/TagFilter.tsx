import { useState } from "react";
import { Button } from "../../../shared/ui";
import type { Option } from "../api";

const same = (a: string[], b: string[]) => a.length === b.length && a.every((id) => b.includes(id));

/**
 * Filters the tasks by tag: a task stays when it has any of the tags picked, and picking none shows every task.
 * What is picked is for this visit; "Đặt làm mặc định" makes it what the page opens with.
 */
export function TagFilter({
  tags,
  picked,
  defaults,
  onPick,
  onSaveDefault,
}: {
  tags: Option[];
  picked: string[];
  defaults: string[];
  onPick: (ids: string[]) => void;
  onSaveDefault: (ids: string[]) => Promise<unknown>;
}) {
  const [error, setError] = useState<string>();
  const toggle = (id: string) => onPick(picked.includes(id) ? picked.filter((x) => x !== id) : [...picked, id]);

  async function saveDefault() {
    setError(undefined);
    try {
      await onSaveDefault(picked);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Không lưu được, hãy thử lại.");
    }
  }

  if (tags.length === 0) return null;
  return (
    <div className="tag-filter" role="group" aria-label="Lọc theo tag">
      <button type="button" className="tag-chip" aria-pressed={picked.length === 0} onClick={() => onPick([])}>
        Tất cả
      </button>
      {tags.map((t) => (
        <button key={t.id} type="button" className={`tag-chip opt-${t.color}`} aria-pressed={picked.includes(t.id)} onClick={() => toggle(t.id)}>
          {t.name}
        </button>
      ))}
      {!same(picked, defaults) && <Button onClick={() => void saveDefault()}>Đặt làm mặc định</Button>}
      {error && <span className="err" role="alert">{error}</span>}
    </div>
  );
}
