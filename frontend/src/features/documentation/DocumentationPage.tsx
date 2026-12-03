import { Card, PageHeader } from "../../shared/ui";
import { DOCUMENTATION, type Section } from "./content";
import "./documentation.css";

const STATUS_LABEL: Record<Section["status"], string> = { done: "Đã có", soon: "Sắp có" };

const Status = ({ status }: { status: Section["status"] }) => <span className={`docs-status ${status}`}>{STATUS_LABEL[status]}</span>;

/** Inline `code` spans in the how-to lines become <kbd>. */
function Line({ text }: { text: string }) {
  return (
    <>
      {text.split(/(`[^`]+`)/).map((part, i) =>
        part.startsWith("`") ? <kbd key={i}>{part.slice(1, -1)}</kbd> : <span key={i}>{part}</span>,
      )}
    </>
  );
}

export function DocumentationPage() {
  return (
    <article className="docs">
      <PageHeader title="Tài liệu" />
      <p className="muted">Những gì ThangHub làm được, và cách dùng. Mục "Sắp có" là kế hoạch, chưa dùng được.</p>

      <Card component="nav" className="docs-toc" aria-label="Mục lục tài liệu">
        <ul>
          {DOCUMENTATION.map((s) => (
            <li key={s.id}>
              <a href={`#${s.id}`}>{s.title}</a> <Status status={s.status} />
            </li>
          ))}
        </ul>
      </Card>

      {DOCUMENTATION.map((s) => (
        <section key={s.id} id={s.id} className="docs-section" aria-labelledby={`${s.id}-title`}>
          <h2 id={`${s.id}-title`}>
            {s.title} <Status status={s.status} />
          </h2>
          {s.intro && <p className="muted">{s.intro}</p>}
          <ul className="docs-features">
            {s.features.map((f) => (
              <Card component="li" key={f.title}>
                <h3>
                  {f.title}
                  {f.story && <span className="story"> · story {f.story}</span>}
                </h3>
                <p>{f.summary}</p>
                {f.howTo && (
                  <ul>
                    {f.howTo.map((h) => (
                      <li key={h}>
                        <Line text={h} />
                      </li>
                    ))}
                  </ul>
                )}
              </Card>
            ))}
          </ul>
        </section>
      ))}
    </article>
  );
}
