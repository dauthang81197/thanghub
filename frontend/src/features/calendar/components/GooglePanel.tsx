import { useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, ConfirmActions, FormError } from "../../../shared/ui";
import { connectGoogle, disconnectGoogle, googleStatus } from "../api";

/**
 * Whether events are being sent to Google Calendar, with the button to start or stop. `leave` goes to Google's
 * consent page; a test replaces it. Nothing is shown when the server has no Google client configured.
 */
export function GooglePanel({ leave = (url: string) => window.location.assign(url) }: { leave?: (url: string) => void }) {
  const { data, reload } = useResource(googleStatus);
  const confirm = useConfirm();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const outcome = new URLSearchParams(window.location.search).get("google");

  if (data?.configured !== true) return null;

  async function connect() {
    setBusy(true);
    setError(undefined);
    try {
      leave((await connectGoogle()).url);
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  }

  async function disconnect() {
    setError(undefined);
    try {
      await disconnectGoogle();
      confirm.cancel();
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const on = data.connected && !data.broken;

  return (
    <div className="google-panel" role="group" aria-label="Google Calendar">
      <span>
        {on
          ? data.waiting > 0
            ? `Google Calendar: còn ${data.waiting} thay đổi đang chờ đẩy.`
            : "Google Calendar: đã kết nối, sự kiện và task có hạn được đẩy sang tự động."
          : data.broken
            ? "Google Calendar: mất quyền truy cập, hãy kết nối lại."
            : "Google Calendar: chưa kết nối."}
      </span>
      {!on && (
        <Button variant="primary" disabled={busy} onClick={() => void connect()}>
          {data.broken ? "Kết nối lại" : "Kết nối Google Calendar"}
        </Button>
      )}
      {data.connected && (
        <ConfirmActions
          confirm={confirm}
          question="Ngừng đẩy sự kiện? Những gì đã có bên Google vẫn giữ nguyên."
          confirmLabel="Xác nhận ngắt"
          deleteLabel="Ngắt kết nối"
          onConfirm={() => void disconnect()}
        />
      )}
      {outcome === "failed" && !on && (
        <p role="alert">Chưa kết nối được. Hãy thử lại và cho phép quyền quản lý sự kiện lịch.</p>
      )}
      <FormError message={error} />
    </div>
  );
}
