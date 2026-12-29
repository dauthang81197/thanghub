import { Card, ColorBadge } from "../../../shared/ui";
import type { Option, Task } from "../api";
import { nameOf, showWhen } from "../labels";

/** The phone view: one compact card per task; pressing it opens every column. */
export function TaskCards({ tasks, options, hidden, onOpen }: { tasks: Task[]; options: Option[]; hidden: string[]; onOpen: (id: string) => void }) {
  const shown = (key: string) => !hidden.includes(key);
  const badge = (id: string | null) => {
    const o = options.find((x) => x.id === id);
    return o && <ColorBadge color={o.color} label={o.name} />;
  };
  return (
    <ul className="taskcards" aria-label="Danh sách task">
      {tasks.map((t) => (
        <li key={t.id}>
          <Card>
            <button type="button" className="taskcard" onClick={() => onOpen(t.id)}>
              <strong>{nameOf(t.title)}</strong>
              <span className="taskcard-meta">
                {shown("status") && badge(t.status)}
                {shown("project") && badge(t.project ?? null)}
                {shown("goal") && badge(t.goal ?? null)}
                {shown("fbPage") && badge(t.fbPage ?? null)}
                {shown("priority") && badge(t.priority)}
                {shown("due") && t.due && <span>Hạn {showWhen(t.due)}</span>}
              </span>
            </button>
          </Card>
        </li>
      ))}
    </ul>
  );
}
