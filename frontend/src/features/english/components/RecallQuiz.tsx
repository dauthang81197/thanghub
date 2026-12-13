import { type FormEvent, useState } from "react";
import { Button, Card as Panel, ErrorBanner, TextField } from "../../../shared/ui";
import { answerCard, type Card } from "../api";
import { blanked, byPriority } from "../recall";
import { canSpeak, speak } from "../speech";

/** Words asked in one round. */
export const ROUND = 10;
/** A word got wrong is asked again after this many others. */
const AGAIN_AFTER = 3;

type Round = { queue: string[]; size: number; missed: string[] };

const start = (cards: Card[]): Round => {
  const queue = byPriority(cards).slice(0, ROUND).map((c) => c.id);
  return { queue, size: queue.length, missed: [] };
};

/** Shows a meaning and asks for the word. The weakest words come first and a missed one comes back. */
export function RecallQuiz({ cards, onAnswered }: { cards: Card[]; onAnswered: () => void }) {
  // The round is fixed when it starts: answers reload the cards, which must not reorder it.
  const [round, setRound] = useState(() => start(cards));
  const [typed, setTyped] = useState("");
  const [result, setResult] = useState<{ correct: boolean } | null>(null);
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);

  const byId = new Map(cards.map((c) => [c.id, c]));
  const queue = round.queue.filter((id) => byId.has(id));
  const card = byId.get(queue[0]);

  async function send(answer: string) {
    if (!card || busy) return;
    setBusy(true);
    setFailed(false);
    try {
      setResult(await answerCard(card.id, answer));
      onAnswered();
    } catch {
      setFailed(true);
    } finally {
      setBusy(false);
    }
  }

  function submit(e: FormEvent) {
    e.preventDefault();
    if (typed.trim()) void send(typed);
  }

  function next() {
    const [head, ...rest] = queue;
    if (!result!.correct) rest.splice(AGAIN_AFTER, 0, head);
    setRound({ ...round, queue: rest, missed: result!.correct || round.missed.includes(head) ? round.missed : [...round.missed, head] });
    setTyped("");
    setResult(null);
  }

  if (!card) {
    return (
      <Panel>
        <div className="flashcard">
          <p className="flashcard-meaning">
            Xong lượt: đúng ngay lần đầu {round.size - round.missed.length}/{round.size} từ.
          </p>
          {round.missed.length > 0 && (
            <p className="flashcard-hint">Cần ôn thêm: {round.missed.map((id) => byId.get(id)?.word).filter(Boolean).join(", ")}</p>
          )}
        </div>
        <div className="flashcard-actions">
          <Button variant="primary" onClick={() => setRound(start(cards))}>
            Lượt mới
          </Button>
        </div>
      </Panel>
    );
  }

  const example = blanked(card.example, card.word);
  return (
    <>
      <p className="flashcards-count" aria-live="polite">
        Còn {queue.length} từ trong lượt
      </p>
      {failed && <ErrorBanner>Chưa chấm được, hãy gửi lại.</ErrorBanner>}
      <Panel>
        <div className="flashcard">
          <p className="flashcard-meaning">{card.meaning}</p>
          {!result && example && <p className="vocab-example">{example}</p>}
          {result && (
            <div className="recall-result" role="status" data-correct={result.correct}>
              <p>{result.correct ? "Đúng rồi" : typed.trim() ? `Chưa đúng, bạn gõ “${typed.trim()}”` : "Đáp án"}</p>
              <p className="flashcard-word">
                {card.word}
                {canSpeak() && (
                  <button type="button" className="vocab-speak" aria-label={`Nghe phát âm ${card.word}`} onClick={() => speak(card.word)}>
                    🔊
                  </button>
                )}
              </p>
              {card.ipa && <p className="vocab-ipa">{card.ipa}</p>}
              <p className="vocab-example">{card.example}</p>
            </div>
          )}
        </div>
        {result ? (
          <div className="flashcard-actions">
            <Button variant="primary" autoFocus onClick={next}>
              Tiếp
            </Button>
          </div>
        ) : (
          <form className="recall-form" aria-label="Gõ lại từ" onSubmit={submit}>
            <TextField
              key={`${card.id} ${queue.length}`}
              label="Từ tiếng Anh"
              value={typed}
              onValueChange={setTyped}
              autoFocus
              autoComplete="off"
              autoCapitalize="none"
              spellCheck={false}
            />
            <div className="flashcard-nav">
              <Button type="submit" variant="primary" disabled={busy || !typed.trim()}>
                Kiểm tra
              </Button>
              <Button
                variant="ghost"
                disabled={busy}
                onClick={() => {
                  setTyped("");
                  void send("");
                }}
              >
                Không nhớ
              </Button>
            </div>
          </form>
        )}
      </Panel>
    </>
  );
}
