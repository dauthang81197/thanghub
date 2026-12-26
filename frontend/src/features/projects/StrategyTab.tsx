import { Button, EmptyState, PageHeader, ProgressBar } from "../../shared/ui";
import { type Goal, strategies } from "./api";
import { EntityDialog } from "./EntityDialog";
import { Row } from "./Row";
import { type ProjectData, progressOf, useEditing } from "./data";

/** Strategies, each with the goals under it and how far their tasks have got. */
export function StrategyTab({ data, onGoals }: { data: ProjectData; onGoals: (strategyId: string) => void }) {
  const { editing, edit, close, saved } = useEditing<ProjectData["strategies"][number]>(data);
  const add = () => edit();
  const under = (id: string): Goal[] => data.goals.filter((g) => g.strategyId === id);

  return (
    <>
      <PageHeader sub title="Chiến lược" action={{ label: "Thêm chiến lược", onClick: add }} />
      {data.strategies.length === 0 ? (
        <EmptyState message="Chưa có chiến lược nào." action={{ label: "Thêm chiến lược", onClick: add }} />
      ) : (
        <ul className="prj-list">
          {data.strategies.map((s) => {
            const goals = under(s.id);
            const { done, total, percent } = progressOf(data.tasks.filter((t) => goals.some((g) => g.id === t.goal)));
            return (
              <Row
                key={s.id}
                name={s.title}
                question="Xóa chiến lược này? Mục tiêu của nó vẫn được giữ."
                onEdit={() => edit(s)}
                onDelete={async () => {
                  await strategies.remove(s.id);
                  await data.reload();
                }}
                onError={data.fail}
                actions={<Button onClick={() => onGoals(s.id)}>Thêm mục tiêu</Button>}
              >
                <strong>{s.title}</strong>
                {s.description && <p className="prj-text">{s.description}</p>}
                <ProgressBar percent={percent} tone="income" />
                <span className="muted">
                  {done}/{total} task xong
                </span>
                {goals.length > 0 && (
                  <ul className="prj-links" aria-label={`Mục tiêu của ${s.title}`}>
                    {goals.map((g) => (
                      <li key={g.id}>{g.title}</li>
                    ))}
                  </ul>
                )}
              </Row>
            );
          })}
        </ul>
      )}
      {editing && (
        <EntityDialog
          title={editing.item ? "Sửa chiến lược" : "Thêm chiến lược"}
          submitLabel={editing.item ? "Lưu" : "Thêm chiến lược"}
          fields={[
            { name: "title", label: "Tên chiến lược" },
            { name: "description", label: "Mô tả", rows: 4 },
          ]}
          initial={editing.item ?? {}}
          onClose={close}
          onSubmit={async (values) => {
            await strategies.save({ ...values, projectId: data.projectId }, editing.item?.id);
            await saved();
          }}
        />
      )}
    </>
  );
}
