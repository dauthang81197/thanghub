import { Button, Card } from "../../../../shared/ui";

const QUESTIONS = [
  "Từ giờ đến ngày lương mỗi ngày tôi nên tiêu bao nhiêu?",
  "Tháng này khoản nào tốn nhất và nên cắt gì?",
  "So với tháng trước tôi chi tăng ở đâu?",
  "Kế hoạch tiết kiệm của tôi có đang đúng hướng không?",
];

/** Ready-made questions: one press puts it in the chat, to be changed or sent. */
export function AskCard({ onAsk }: { onAsk: (question: string) => void }) {
  return (
    <Card component="section" aria-label="Hỏi trợ lý" className="ask">
      <h3>Hỏi trợ lý</h3>
      <div className="ask-list">
        {QUESTIONS.map((q) => (
          <Button key={q} onClick={() => onAsk(q)}>
            {q}
          </Button>
        ))}
      </div>
    </Card>
  );
}
