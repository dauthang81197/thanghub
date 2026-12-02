import { DOCUMENTATION, type Section } from "./docs-content";

const STATUS_LABEL: Record<Section["status"], string> = { done: "Đã có", soon: "Sắp có" };

/** Inline `code` spans in the how-to lines become <kbd>/<code>. */
function Line({ text }: { text: string }) {
  return (
    <>
      {text.split(/(`[^`]+`)/).map((part, i) =>
        part.startsWith("`") ? <kbd key={i}>{part.slice(1, -1)}</kbd> : <span key={i}>{part}</span>,
      )}
    </>
  );
}

export default function Documentation() {
  return (
    <article className="docs">
      <div className="head">
        <h1>Tài liệu</h1>
      </div>
      <p className="muted">Những gì ThangHub làm được, và cách dùng. Mục "Sắp có" là kế hoạch, chưa dùng được.</p>

      <nav className="card docs-toc" aria-label="Mục lục tài liệu">
        <ul>
          {DOCUMENTATION.map((s) => (
            <li key={s.id}>
              <a href={`#${s.id}`}>{s.title}</a> <span className={`badge ${s.status}`}>{STATUS_LABEL[s.status]}</span>
            </li>
          ))}
        </ul>
      </nav>

      {DOCUMENTATION.map((s) => (
        <section key={s.id} id={s.id} className="docs-section" aria-labelledby={`${s.id}-title`}>
          <h2 id={`${s.id}-title`}>
            {s.title} <span className={`badge ${s.status}`}>{STATUS_LABEL[s.status]}</span>
          </h2>
          {s.intro && <p className="muted">{s.intro}</p>}
          <ul className="docs-features">
            {s.features.map((f) => (
              <li key={f.title} className="card">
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
              </li>
            ))}
          </ul>
        </section>
      ))}
    </article>
  );
}
