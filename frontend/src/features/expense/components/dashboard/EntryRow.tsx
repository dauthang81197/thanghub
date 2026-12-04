import { useState } from "react";
import { errorMessage, isGone } from "../../../../shared/api";
import { useConfirm } from "../../../../shared/hooks/useConfirm";
import { money, showDate } from "../../../../shared/lib/format";
import { Badge, Button, ConfirmActions, FormError } from "../../../../shared/ui";
import { deleteEntry, type Entry } from "../../api";
import { KIND_LABEL, KIND_SIGN, KIND_TONE } from "../../labels";

export function EntryRow({
  entry: e,
  onEdit,
  onChanged,
  onGone,
}: {
  entry: Entry;
  onEdit: (entry: Entry) => void;
  onChanged: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const confirm = useConfirm();
  const [error, setError] = useState<string>();

  async function remove() {
    try {
      await deleteEntry(e.id);
      await onChanged();
    } catch (err) {
      if (isGone(err)) await onGone();
      else setError(errorMessage(err));
    }
  }

  return (
    <li className="entry">
      <span className="date">{showDate(e.date)}</span>
      <Badge tone={KIND_TONE[e.kind]} label={KIND_LABEL[e.kind]} />
      <span className="what">
        <span className="cat-name">{e.categoryName}</span>
        {e.note && <span className="note">{e.note}</span>}
      </span>
      <span className={`amt money ${KIND_TONE[e.kind]}`}>
        {/* On phones the badge is hidden, so a savings row says which way the money went here. */}
        {KIND_TONE[e.kind] === "saving" && <span className="way">{KIND_LABEL[e.kind]} </span>}
        {KIND_SIGN[e.kind]}
        {money(e.amount)}
      </span>
      <span className="acts">
        <ConfirmActions confirm={confirm} question="Xóa khoản này? Không khôi phục được." onConfirm={() => void remove()}>
          <Button variant="ghost" onClick={() => onEdit(e)}>
            Sửa
          </Button>
        </ConfirmActions>
      </span>
      <FormError message={error} className="wide" />
    </li>
  );
}
