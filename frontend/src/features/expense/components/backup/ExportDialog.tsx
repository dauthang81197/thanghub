import { useState } from "react";
import { errorMessage } from "../../../../shared/api";
import { useResource } from "../../../../shared/hooks/useResource";
import { showDate } from "../../../../shared/lib/format";
import { Button, Dialog, ErrorBanner, FormError, Skeleton } from "../../../../shared/ui";
import { type Backups, backUpNow, downloadBackup, downloadWorkbook, getBackups } from "../../api";

const VIETNAM = "Asia/Ho_Chi_Minh";
const moment = (instant: string) =>
  new Intl.DateTimeFormat("vi-VN", { dateStyle: "short", timeStyle: "short", timeZone: VIETNAM }).format(new Date(instant));
/** "2026-12-04" for the day it is in Vietnam. */
const today = () => new Intl.DateTimeFormat("en-CA", { timeZone: VIETNAM }).format(new Date());

/** Download the data as a workbook, and see or make the backups kept on the server's storage. */
export function ExportDialog({ onClose }: { onClose: () => void }) {
  const { data, loadError, reload, loading } = useResource(getBackups);
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string>();
  const [done, setDone] = useState("");

  async function run(name: string, action: () => Promise<unknown>, said = "") {
    setBusy(name);
    setError(undefined);
    setDone("");
    try {
      await action();
      setDone(said);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      // A failed backup is also something to show.
      if (name === "backup") await reload();
      setBusy(null);
    }
  }

  return (
    // Nothing is typed here.
    <Dialog title="Xuất Excel" onClose={onClose} unsaved={() => false}>
      <div className="import export">
        <p className="hint">File gồm giao dịch, tổng hợp theo tháng, chi theo danh mục và kế hoạch tiết kiệm. Không gồm ngân sách và mục tiêu.</p>
        <Button variant="primary" data-autofocus disabled={busy !== null} onClick={() => void run("current", () => downloadWorkbook(today()))}>
          {busy === "current" ? "Đang tạo file…" : "Tải file Excel hiện tại"}
        </Button>
        <h3>Sao lưu</h3>
        {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được tình trạng sao lưu, hãy thử lại.</ErrorBanner>}
        {loading && <Skeleton />}
        {data && <State backups={data} />}
        <FormError message={error} />
        <p role="status" className="hint">
          {done}
        </p>
        {data?.configured && (
          <>
            <Button disabled={busy !== null} onClick={() => void run("backup", backUpNow, "Đã sao lưu.")}>
              {busy === "backup" ? "Đang sao lưu…" : "Sao lưu ngay"}
            </Button>
            {data.files.length > 0 && (
              <ul className="backups" aria-label="Các bản sao lưu">
                {data.files.map((f) => (
                  <li key={f.day}>
                    <span>
                      {showDate(f.day)}
                      <span className="hint"> · {f.entries} khoản</span>
                    </span>
                    <Button
                      variant="ghost"
                      disabled={busy !== null}
                      aria-label={`Tải bản ngày ${showDate(f.day)}`}
                      onClick={() => void run(f.day, () => downloadBackup(f.day))}
                    >
                      Tải
                    </Button>
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
        <div className="import-actions">
          <Button onClick={onClose}>Đóng</Button>
        </div>
      </div>
    </Dialog>
  );
}

function State({ backups: b }: { backups: Backups }) {
  if (!b.configured) return <p>Chưa cấu hình nơi sao lưu (Cloudflare R2). Bạn vẫn tải được file hiện tại.</p>;
  const newest = b.files[0];
  return (
    <>
      <p>
        {newest
          ? `Bản mới nhất lúc ${moment(newest.createdAt)}, ${b.upToDate ? "đã gồm mọi thay đổi." : "còn thay đổi chưa sao lưu."}`
          : "Chưa có bản sao lưu nào."}
      </p>
      <p className="hint">
        {b.auto ? "Tự sao lưu vài phút sau khi dữ liệu đổi, giữ 30 ngày gần nhất." : "Máy này không tự sao lưu; bấm \"Sao lưu ngay\"."}
      </p>
      {b.failure && (
        <p className="err">
          Lần sao lưu lúc {moment(b.failure.at)} bị lỗi: {b.failure.reason}.
        </p>
      )}
    </>
  );
}
