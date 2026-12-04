import { usePrivacy } from "../../../../shared/privacy";
import { Card, EmptyState } from "../../../../shared/ui";
import type { Entry } from "../../api";
import { EntryRow } from "./EntryRow";

export function EntryList({
  entries,
  onAdd,
  onEdit,
  onChanged,
  onGone,
}: {
  entries: Entry[];
  onAdd: () => void;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const { covered } = usePrivacy();
  const shown = covered ? entries.filter((e) => e.kind !== "income") : entries;
  const hidden = entries.length - shown.length;
  if (entries.length === 0) {
    return <EmptyState message="Chưa có khoản nào trong tháng này." action={{ label: "Thêm khoản đầu tiên", onClick: onAdd }} />;
  }
  return (
    <Card>
      <h3>Các khoản trong tháng</h3>
      {hidden > 0 && <p className="muted">Đang ẩn {hidden} khoản thu.</p>}
      <ul aria-label="Các khoản trong tháng" className="entries">
        {shown.map((e) => (
          <EntryRow key={e.id} entry={e} onEdit={onEdit} onChanged={onChanged} onGone={onGone} />
        ))}
      </ul>
    </Card>
  );
}
