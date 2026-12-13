import { useEffect, useMemo, useState } from "react";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, EmptyState, ErrorBanner, SegmentedControl, Skeleton } from "../../shared/ui";
import { listCards } from "./api";
import { RecallQuiz } from "./components/RecallQuiz";
import { RecallReport } from "./components/RecallReport";
import { byPriority } from "./recall";
import { canSpeak, speak } from "./speech";

const load = () => listCards("");

type Tab = "browse" | "quiz" | "report";
const TABS: { value: Tab; label: string }[] = [
  { value: "browse", label: "Xem thẻ" },
  { value: "quiz", label: "Kiểm tra" },
  { value: "report", label: "Phân tích" },
];

/** Fisher-Yates on a copy; `random` is passed in so a test can fix the order. */
export function shuffled<T>(items: T[], random: () => number = Math.random): T[] {
  const out = [...items];
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

/**
 * The words noted in Học tiếng Anh: turned over one card at a time, typed back from their meaning, or counted
 * by how well they are remembered. The least remembered come first.
 */
export function FlashcardPage({ dataVersion = 0, onOpenEnglish }: { dataVersion?: number; onOpenEnglish?: () => void }) {
  const cards = useResource(load);
  const { reload } = cards;
  const [order, setOrder] = useState<string[] | null>(null);
  const [index, setIndex] = useState(0);
  const [turned, setTurned] = useState(false);
  const [tab, setTab] = useState<Tab>("browse");

  useEffect(() => {
    if (dataVersion > 0) void reload();
  }, [dataVersion, reload]);

  const byId = useMemo(() => new Map((cards.data ?? []).map((c) => [c.id, c])), [cards.data]);
  // cards added or deleted since the deck was made join or leave it; the chosen order is kept for the rest
  const deck = useMemo(() => {
    const all = byPriority(cards.data ?? []);
    if (!order) return all;
    const kept = order.filter((id) => byId.has(id)).map((id) => byId.get(id)!);
    const known = new Set(order);
    return [...kept, ...all.filter((c) => !known.has(c.id))];
  }, [cards.data, order, byId]);

  const position = Math.min(index, Math.max(deck.length - 1, 0));
  const card = deck[position];

  function go(to: number) {
    setIndex(to);
    setTurned(false);
  }

  return (
    <section className="flashcards" aria-label="Flashcard">
      <h1 className="flashcards-title">Flashcard</h1>
      {cards.loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được các thẻ, hãy thử lại.</ErrorBanner>}
      {cards.data === null ? (
        !cards.loadError && <Skeleton />
      ) : deck.length === 0 ? (
        <EmptyState
          message="Chưa có từ nào để học. Hãy ghi từ vựng ở trang Học tiếng Anh, thẻ sẽ hiện ở đây."
          action={onOpenEnglish ? { label: "Đến Học tiếng Anh", onClick: onOpenEnglish } : undefined}
        />
      ) : (
        <>
          <div className="flashcards-tabs">
            <SegmentedControl
              label="Cách học"
              options={TABS}
              value={tab}
              onValueChange={(next) => {
                setTab(next);
                go(0);
              }}
            />
          </div>
          {tab === "quiz" && <RecallQuiz cards={cards.data} onAnswered={() => void reload()} />}
          {tab === "report" && <RecallReport cards={cards.data} />}
          {tab === "browse" && (
        <>
          <p className="flashcards-count" aria-live="polite">
            Thẻ {position + 1} / {deck.length}
          </p>
          <Card>
            <div className="flashcard" data-turned={turned}>
              <p className="flashcard-word">
                {card.word}
                {canSpeak() && (
                  <button type="button" className="vocab-speak" aria-label={`Nghe phát âm ${card.word}`} onClick={() => speak(card.word)}>
                    🔊
                  </button>
                )}
              </p>
              {card.ipa && <p className="vocab-ipa">{card.ipa}</p>}
              {turned ? (
                <div className="flashcard-back">
                  <p className="flashcard-meaning">{card.meaning}</p>
                  <p className="vocab-example">{card.example}</p>
                </div>
              ) : (
                <p className="flashcard-hint">Nghĩ nghĩa của từ này, rồi lật thẻ để kiểm tra.</p>
              )}
            </div>
            <div className="flashcard-actions">
              <Button variant="primary" onClick={() => setTurned(!turned)}>
                {turned ? "Ẩn nghĩa" : "Lật thẻ"}
              </Button>
            </div>
          </Card>
          <div className="flashcard-nav">
            <Button disabled={position === 0} onClick={() => go(position - 1)}>
              Thẻ trước
            </Button>
            <Button disabled={position >= deck.length - 1} onClick={() => go(position + 1)}>
              Thẻ sau
            </Button>
            <Button
              variant="ghost"
              disabled={deck.length < 2}
              onClick={() => {
                setOrder(shuffled(deck.map((c) => c.id)));
                go(0);
              }}
            >
              Xáo trộn
            </Button>
          </div>
        </>
          )}
        </>
      )}
    </section>
  );
}
