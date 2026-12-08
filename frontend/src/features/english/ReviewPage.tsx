import { useEffect, useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { type LessonRef, listNotes } from "./api";
import { LessonDialog } from "./components/LessonDialog";
import "./english.css";

const vietnamDay = (date: Date) => date.toLocaleDateString("en-CA", { timeZone: "Asia/Ho_Chi_Minh" });

function due(sessionAt: string | null) {
  if (sessionAt === null) return "Chưa xếp lịch";
  const date = new Date(sessionAt);
  if (vietnamDay(date) === vietnamDay(new Date())) return "Ôn hôm nay";
  return `Buổi ôn ${date.toLocaleDateString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh", day: "2-digit", month: "2-digit" })}`;
}

/** Earliest session first; lessons without one go last. */
const bySession = (a: LessonRef, b: LessonRef) => (a.sessionAt ?? "9").localeCompare(b.sessionAt ?? "9");

/** Every review lesson in one place, the ones still to pass first; passing its quiz finishes the review task. */
export function ReviewPage({
  dataVersion = 0,
  pollMs = 3000,
  onOpenEnglish,
}: {
  dataVersion?: number;
  pollMs?: number;
  onOpenEnglish?: () => void;
} = {}) {
  const { data: notes, loadError, reload, loading } = useResource(listNotes);
  useOnBump(dataVersion, () => void reload());
  const [opened, setOpened] = useState<string | undefined>(
    () => new URLSearchParams(window.location.search).get("lesson") ?? undefined,
  );

  const working = (notes ?? []).some((n) => n.status === "processing");
  useEffect(() => {
    if (!working) return;
    const timer = setInterval(() => void reload(), pollMs);
    return () => clearInterval(timer);
  }, [working, pollMs, reload]);

  const lessons = (notes ?? []).flatMap((n) => n.lessons).filter((l) => l.status === "ready");
  const open = lessons.filter((l) => !l.passed).sort(bySession);
  const passed = lessons.filter((l) => l.passed).sort(bySession).reverse();

  const list = (label: string, items: LessonRef[], action: string) => (
    <ul className="review-list" aria-label={label}>
      {items.map((l) => (
        <li key={l.id}>
          <Card>
            <div className="review-item">
              <div>
                <p className="review-topic">{l.topic}</p>
                <p className="review-meta">
                  {l.passed
                    ? `Đã đạt ${l.bestScore}/10`
                    : `${due(l.sessionAt)}${l.bestScore === null ? "" : ` · cao nhất ${l.bestScore}/10`}`}
                </p>
              </div>
              <Button variant={l.passed ? "ghost" : "primary"} aria-label={`${action}: ${l.topic}`} onClick={() => setOpened(l.id)}>
                {action}
              </Button>
            </div>
          </Card>
        </li>
      ))}
    </ul>
  );

  return (
    <section className="english" aria-busy={loading}>
      <PageHeader title="Ôn lỗi" />
      {working && <p role="status">Đang viết bài ôn mới, bài sẽ hiện ở đây…</p>}
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được các bài ôn, hãy thử lại.</ErrorBanner>}
      {notes === null ? (
        !loadError && <Skeleton />
      ) : lessons.length === 0 ? (
        <>
          <EmptyState message="Chưa có bài ôn nào. Ghi các lỗi tiếng Anh bạn vừa mắc để có bài ôn." />
          {onOpenEnglish && <Button onClick={onOpenEnglish}>Ghi lỗi</Button>}
        </>
      ) : (
        <>
          <h2 className="review-heading">Cần ôn ({open.length})</h2>
          {open.length === 0 ? <p>Bạn đã đạt hết các bài.</p> : list("Cần ôn", open, "Làm bài")}
          {passed.length > 0 && (
            <>
              <h2 className="review-heading">Đã đạt ({passed.length})</h2>
              {list("Đã đạt", passed, "Xem lại")}
            </>
          )}
        </>
      )}
      {opened && <LessonDialog id={opened} onClose={() => setOpened(undefined)} onMarked={() => void reload()} pollMs={pollMs} />}
    </section>
  );
}
