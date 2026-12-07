import { useCallback, useEffect, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useResource } from "../../../shared/hooks/useResource";
import { Button, Card, ConfirmActions, EmptyState, ErrorBanner, FormError, Skeleton, TextField } from "../../../shared/ui";
import {
  type Card as FlashCard,
  type VocabNote,
  deleteCard,
  listCards,
  listVocabNotes,
  MAX_NOTE,
  retryVocab,
  submitVocab,
  updateCard,
} from "../api";

/** Reads a word aloud with the voice of the browser; nothing is sent anywhere. Null when the browser has none. */
function speak(word: string) {
  const synth = typeof window !== "undefined" ? window.speechSynthesis : undefined;
  if (!synth) return;
  synth.cancel();
  const utterance = new SpeechSynthesisUtterance(word);
  utterance.lang = "en-US";
  utterance.rate = 0.9;
  synth.speak(utterance);
}

const canSpeak = () => typeof window !== "undefined" && "speechSynthesis" in window && typeof SpeechSynthesisUtterance !== "undefined";

const NOTE_TEXT: Partial<Record<VocabNote["status"], string>> = {
  processing: "Đang tạo thẻ…",
  failed: "Chưa tạo được thẻ",
  empty: "Không tìm thấy từ vựng nào",
};

/** Words learnt: a free note becomes cards that can be searched, edited and deleted. Cards have no picture yet. */
export function VocabSection({ pollMs = 3000 }: { pollMs?: number }) {
  const [text, setText] = useState("");
  const [query, setQuery] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string>();
  const loadCards = useCallback(() => listCards(query.trim()), [query]);
  const cards = useResource(loadCards);
  const notes = useResource(listVocabNotes);

  const working = (notes.data ?? []).some((n) => n.status === "processing");
  const { reload: reloadNotes } = notes;
  const { reload: reloadCards } = cards;
  useEffect(() => {
    if (!working) return;
    const timer = setInterval(() => {
      void reloadNotes();
      void reloadCards();
    }, pollMs);
    return () => clearInterval(timer);
  }, [working, pollMs, reloadNotes, reloadCards]);

  async function send() {
    setSending(true);
    setError(undefined);
    try {
      await submitVocab(text);
      setText("");
      await Promise.all([reloadNotes(), reloadCards()]);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSending(false);
    }
  }

  async function retry(id: string) {
    setError(undefined);
    try {
      await retryVocab(id);
      await Promise.all([reloadNotes(), reloadCards()]);
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const open = (notes.data ?? []).filter((n) => n.status !== "done");

  return (
    <section className="vocab" aria-label="Từ vựng">
      <h2 className="vocab-title">Từ vựng</h2>
      <Card>
        <form
          className="english-form"
          onSubmit={(e) => {
            e.preventDefault();
            void send();
          }}
        >
          <TextField
            label="Từ vựng đã học"
            hint={`Gõ tự do, ví dụ: hôm nay học reluctant, ubiquitous, to cope with. Tối đa ${MAX_NOTE} ký tự.`}
            rows={3}
            value={text}
            onValueChange={setText}
          />
          <FormError message={error} />
          <div className="english-actions">
            <Button type="submit" variant="primary" disabled={sending || text.trim() === ""}>
              {sending ? "Đang gửi…" : "Tạo thẻ"}
            </Button>
          </div>
        </form>
      </Card>

      {open.length > 0 && (
        <ul aria-label="Ghi chú từ vựng chưa xong" className="english-notes">
          {open.map((n) => (
            <li key={n.id}>
              <Card>
                <p className="english-text">{n.text}</p>
                <p className="english-status" data-status={n.status}>
                  {NOTE_TEXT[n.status]}
                  {n.status === "failed" && (
                    <Button variant="ghost" onClick={() => void retry(n.id)}>
                      Thử lại
                    </Button>
                  )}
                </p>
              </Card>
            </li>
          ))}
        </ul>
      )}

      <TextField label="Tìm thẻ" hint="Tìm theo từ hoặc nghĩa" value={query} onValueChange={setQuery} />
      {cards.loadError && <ErrorBanner onRetry={() => void reloadCards()}>Không tải được các thẻ, hãy thử lại.</ErrorBanner>}
      {cards.data === null ? (
        !cards.loadError && <Skeleton />
      ) : cards.data.length === 0 ? (
        <EmptyState message={query.trim() ? "Không có thẻ nào khớp." : "Chưa có thẻ nào. Gõ các từ bạn vừa học để tạo thẻ."} />
      ) : (
        <ul aria-label="Thẻ từ vựng" className="vocab-cards">
          {cards.data.map((c) => (
            <CardRow key={c.id} card={c} onChanged={() => void reloadCards()} />
          ))}
        </ul>
      )}
    </section>
  );
}

function CardRow({ card, onChanged }: { card: FlashCard; onChanged: () => void }) {
  const confirm = useConfirm();
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState({ word: card.word, ipa: card.ipa, meaning: card.meaning, example: card.example });
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function save() {
    setBusy(true);
    setError(undefined);
    try {
      await updateCard(card.id, draft);
      setEditing(false);
      onChanged();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    setBusy(true);
    setError(undefined);
    try {
      await deleteCard(card.id);
      onChanged();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  }

  return (
    <li>
      <Card>
        {editing ? (
          <form
            className="english-form"
            onSubmit={(e) => {
              e.preventDefault();
              void save();
            }}
          >
            <TextField label="Từ" value={draft.word} onValueChange={(word) => setDraft({ ...draft, word })} />
            <TextField label="Cách đọc (IPA)" value={draft.ipa} onValueChange={(ipa) => setDraft({ ...draft, ipa })} />
            <TextField label="Nghĩa" value={draft.meaning} onValueChange={(meaning) => setDraft({ ...draft, meaning })} />
            <TextField label="Ví dụ" value={draft.example} onValueChange={(example) => setDraft({ ...draft, example })} />
            <FormError message={error} />
            <div className="english-actions">
              <Button variant="ghost" onClick={() => setEditing(false)}>
                Hủy
              </Button>
              <Button type="submit" variant="primary" disabled={busy}>
                Lưu
              </Button>
            </div>
          </form>
        ) : (
          <>
            <p className="vocab-word">
              {card.word}
              {canSpeak() && (
                <button type="button" className="vocab-speak" aria-label={`Nghe phát âm ${card.word}`} onClick={() => speak(card.word)}>
                  🔊
                </button>
              )}
            </p>
            {card.ipa && <p className="vocab-ipa">{card.ipa}</p>}
            <p>{card.meaning}</p>
            <p className="vocab-example">{card.example}</p>
            <FormError message={error} />
            <div className="vocab-actions">
              <ConfirmActions
                confirm={confirm}
                question={`Xóa thẻ "${card.word}"?`}
                onConfirm={() => void remove()}
                deleteAriaLabel={`Xóa thẻ ${card.word}`}
                busy={busy}
              >
                <Button variant="ghost" aria-label={`Sửa thẻ ${card.word}`} onClick={() => setEditing(true)}>
                  Sửa
                </Button>
              </ConfirmActions>
            </div>
          </>
        )}
      </Card>
    </li>
  );
}
