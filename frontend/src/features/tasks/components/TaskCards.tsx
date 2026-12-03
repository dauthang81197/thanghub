import { Card, ColorBadge } from "../../../shared/ui";
import type { Option, Task } from "../api";
import { nameOf, showWhen } from "../labels";

/** The phone view: one compact card per task; pressing it opens every column. */
export function TaskCards({ tasks, options, onOpen }: { tasks: Task[]; options: Option[]; onOpen: (id: string) => void }) {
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
                {badge(t.status)}
                {badge(t.priority)}
                {t.due && <span>Hạn {showWhen(t.due)}</span>}
              </span>
            </button>
          </Card>
        </li>
      ))}
    </ul>
  );
}
