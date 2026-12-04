import { useState } from "react";
import { errorMessage } from "../../../shared/api";
import { Button, FormError } from "../../../shared/ui";
import { cancelChanges, type ChatMessage, confirmChanges, type Line } from "../api";

function Value({ before, after }: Line) {
  if (before !== null && after !== null && before !== after) {
    return (
      <>
        <s>{before}</s> → <strong>{after}</strong>
      </>
    );
  }
  return <>{after ?? before}</>;
}

const OUTCOME = { done: "Đã thực hiện", cancelled: "Đã hủy, không có gì thay đổi" } as const;

/** What the assistant proposes to change. Nothing happens until the person confirms here. */
export function ChangeCard({
  message,
  onSettled,
  onUnknown,
}: {
  message: ChatMessage;
  onSettled: (message: ChatMessage) => void;
  /** The answer was lost: what the server did is not known. */
  onUnknown: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();

  async function settle(action: (id: string) => Promise<ChatMessage>) {
    setBusy(true);
    setError(undefined);
    try {
      onSettled(await action(message.id));
    } catch (err) {
      setError(errorMessage(err));
      onUnknown();
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className={`chat-card ${message.status}`} role="group" aria-label="Thay đổi được đề xuất">
      <ol className="chat-changes">
        {message.changes.map((change, i) => (
          <li key={i}>
            <strong>{change.title}</strong>
            <dl>
              {change.lines
                .filter((l) => l.before !== null || l.after !== null)
                .map((l) => (
                  <div key={l.label}>
                    <dt>{l.label}</dt>
                    <dd>
                      <Value {...l} />
                    </dd>
                  </div>
                ))}
            </dl>
          </li>
        ))}
      </ol>
      {message.status === "pending" ? (
        <div className="chat-card-acts">
          <Button variant="ghost" disabled={busy} onClick={() => void settle(cancelChanges)}>
            Hủy
          </Button>
          <Button disabled={busy} onClick={() => void settle(confirmChanges)}>
            {message.changes.length > 1 ? `Xác nhận ${message.changes.length} thay đổi` : "Xác nhận"}
          </Button>
        </div>
      ) : (
        <p className="chat-outcome" role="status">
          {message.status === "failed" ? message.statusNote : OUTCOME[message.status as keyof typeof OUTCOME]}
        </p>
      )}
      <FormError message={error} />
    </div>
  );
}
