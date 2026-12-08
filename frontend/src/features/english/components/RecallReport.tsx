import { Card as Panel } from "../../../shared/ui";
import type { Card } from "../api";
import { byPriority, KNOWN_AFTER, LEVELS, levelOf } from "../recall";

const dayOf = (instant: string) => new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit", timeZone: "Asia/Ho_Chi_Minh" }).format(new Date(instant));

/** How well the words are remembered: how many at each level, then each word, weakest first. */
export function RecallReport({ cards }: { cards: Card[] }) {
  const right = cards.reduce((n, c) => n + c.rightCount, 0);
  const asked = cards.reduce((n, c) => n + c.rightCount + c.wrongCount, 0);
  return (
    <>
      <ul className="recall-levels" aria-label="Số từ theo mức nhớ">
        {LEVELS.map((level) => (
          <li key={level.key} data-level={level.key}>
            <strong>{cards.filter((c) => levelOf(c) === level.key).length}</strong> {level.label}
          </li>
        ))}
      </ul>
      <p className="flashcards-count">
        {asked ? `Gõ đúng ${Math.round((right / asked) * 100)}% trong ${asked} lần trả lời.` : "Chưa kiểm tra lần nào."} “Đã nhớ” là gõ đúng ở {KNOWN_AFTER}{" "}
        ngày khác nhau; gõ sai thì tính lại từ đầu.
      </p>
      <Panel>
        <table className="recall-table" aria-label="Mức nhớ từng từ">
          <thead>
            <tr>
              <th scope="col">Từ</th>
              <th scope="col">Mức</th>
              <th scope="col">Đúng</th>
              <th scope="col">Sai</th>
              <th scope="col">Lần cuối</th>
            </tr>
          </thead>
          <tbody>
            {byPriority(cards).map((c) => (
              <tr key={c.id}>
                <th scope="row">{c.word}</th>
                <td data-level={levelOf(c)}>{LEVELS.find((l) => l.key === levelOf(c))!.label}</td>
                <td>{c.rightCount}</td>
                <td>{c.wrongCount}</td>
                <td>{c.answeredAt ? dayOf(c.answeredAt) : "—"}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Panel>
    </>
  );
}
