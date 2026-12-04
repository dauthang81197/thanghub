import { useState } from "react";
import { errorMessage, isGone } from "../../../../shared/api";
import { money, showDate } from "../../../../shared/lib/format";
import { Badge, Button, FormError } from "../../../../shared/ui";
import { deleteEntry, type Entry, type Recorded } from "../../api";
import { KIND_LABEL } from "../../labels";

/** One entry the assistant recorded, with the two ways to correct it. */
export function EntryCard({
  recorded: { id, entry },
  onEdit,
  onDeleted,
}: {
  recorded: Recorded;
  onEdit: (entry: Entry) => void;
  onDeleted: (id: string) => void;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();

  async function undo() {
    setBusy(true);
    setError(undefined);
    try {
      await deleteEntry(id);
      onDeleted(id);
    } catch (err) {
      if (isGone(err)) onDeleted(id); // someone got there first: the card says so
      else setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  if (!entry) return <li className="chat-card gone">Khoản đã xóa</li>;
  return (
    <li className="chat-card">
      <div className="chat-card-head">
        <Badge tone={entry.kind} label={KIND_LABEL[entry.kind]} />
        <strong>{entry.categoryName}</strong>
        <span className={`money ${entry.kind}`}>
          {entry.kind === "income" ? "+" : "−"}
          {money(entry.amount)}
        </span>
      </div>
      <div className="chat-card-note">
        {showDate(entry.date)}
        {entry.note && ` · ${entry.note}`}
      </div>
      <div className="chat-card-acts">
        <Button variant="ghost" disabled={busy} onClick={() => onEdit(entry)}>
          Sửa
        </Button>
        <Button variant="ghost" disabled={busy} onClick={() => void undo()}>
          Hoàn tác
        </Button>
      </div>
      <FormError message={error} />
    </li>
  );
}
