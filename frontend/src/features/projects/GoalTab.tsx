import { useState } from "react";
import { Button, EmptyState, PageHeader, ProgressBar } from "../../shared/ui";
import { type Goal, goals } from "./api";
import { type ProjectData, progressOf, useEditing } from "./data";
import { EntityDialog } from "./EntityDialog";
import { Row } from "./Row";

const day = (date: string) => date.split("-").reverse().join("/");

/** Goals, each under a strategy or none, with the tasks that serve it. `forStrategy` opens a new goal under it. */
export function GoalTab({
  data,
  forStrategy,
  onAddTask,
  onOpenTask,
  onDialogClosed,
}: {
  data: ProjectData;
  forStrategy?: string;
  onAddTask: (goalId: string, title: string) => Promise<void>;
  onOpenTask: (id: string) => void;
  onDialogClosed: () => void;
}) {
  const { editing, edit, close, saved } = useEditing<Goal>(data, !!forStrategy);
  const [tasking, setTasking] = useState<Goal>();
  const add = () => edit();
  const closeGoal = () => {
    close();
    onDialogClosed();
  };

  return (
    <>
      <PageHeader sub title="Mục tiêu" action={{ label: "Thêm mục tiêu", onClick: add }} />
      {data.goals.length === 0 ? (
        <EmptyState message="Chưa có mục tiêu nào." action={{ label: "Thêm mục tiêu", onClick: add }} />
      ) : (
        <ul className="prj-list">
          {data.goals.map((g) => {
            const tasks = data.tasks.filter((t) => t.goal === g.id);
            const { done, total, percent } = progressOf(tasks);
            const strategy = data.strategies.find((s) => s.id === g.strategyId);
            return (
              <Row
                key={g.id}
                name={g.title}
                question="Xóa mục tiêu này? Task của nó vẫn được giữ."
                onEdit={() => edit(g)}
                onDelete={async () => {
                  await goals.remove(g.id);
                  await data.reload();
                }}
                onError={data.fail}
                actions={
                  <Button onClick={() => setTasking(g)} aria-label={`Thêm task cho ${g.title}`}>
                    Thêm task
                  </Button>
                }
              >
                <strong>{g.title}</strong>
                <span className="muted">
                  {strategy ? `Chiến lược: ${strategy.title}` : "Chưa thuộc chiến lược nào"}
                  {g.dueDate && ` · Hạn ${day(g.dueDate)}`}
                </span>
                {g.description && <p className="prj-text">{g.description}</p>}
                <ProgressBar percent={percent} tone="income" />
                <span className="muted">
                  {done}/{total} task xong ({percent}%)
                </span>
                {tasks.length > 0 && (
                  <ul className="prj-links" aria-label={`Task của ${g.title}`}>
                    {tasks.map((t) => (
                      <li key={t.id}>
                        <button type="button" className="link-btn" data-done={t.done || undefined} onClick={() => onOpenTask(t.id)}>
                          {t.title || "(Chưa đặt tên)"}
                        </button>
                        {t.done && <span className="sr"> (đã xong)</span>}
                      </li>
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
          title={editing.item ? "Sửa mục tiêu" : "Thêm mục tiêu"}
          submitLabel={editing.item ? "Lưu" : "Thêm mục tiêu"}
          fields={[
            { name: "title", label: "Tên mục tiêu" },
            { name: "strategyId", label: "Chiến lược", options: [{ value: "", label: "—" }, ...data.strategies.map((s) => ({ value: s.id, label: s.title }))] },
            { name: "dueDate", label: "Hạn", type: "date" },
            { name: "description", label: "Mô tả", rows: 3 },
          ]}
          initial={editing.item ?? { strategyId: forStrategy }}
          onClose={closeGoal}
          onSubmit={async ({ strategyId, dueDate, ...values }) => {
            await goals.save({ ...values, strategyId: strategyId || null, dueDate: dueDate || null, projectId: data.projectId }, editing.item?.id);
            onDialogClosed();
            await saved();
          }}
        />
      )}
      {tasking && (
        <EntityDialog
          title={`Thêm task cho ${tasking.title}`}
          submitLabel="Thêm task"
          fields={[{ name: "title", label: "Tên task" }]}
          initial={{}}
          onClose={() => setTasking(undefined)}
          onSubmit={async ({ title }) => {
            await onAddTask(tasking.id, title);
            setTasking(undefined);
            await data.reload();
          }}
        />
      )}
    </>
  );
}
