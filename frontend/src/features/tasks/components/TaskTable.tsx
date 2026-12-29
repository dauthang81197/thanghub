import { Fragment, type ReactNode } from "react";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Card, ConfirmActions } from "../../../shared/ui";
import type { Task, TaskPatch } from "../api";
import type { Sort } from "../filtering";
import { allColumns, type ColumnInfo, nameOf } from "../labels";
import type { TaskActions } from "../useTasks";
import { choosable } from "../links";
import { ChoiceCell, DateCell, LinkedCell, SelectCell, TextCell } from "./cells";
import { CustomCell } from "./CustomCell";

export function TaskTable({
  actions,
  tasks,
  fresh,
  sort,
  onSort,
  onColumn,
}: {
  actions: TaskActions;
  tasks: Task[];
  fresh?: string;
  sort?: Sort;
  onSort: (key: string) => void;
  onColumn: (key: string) => void;
}) {
  const shown = allColumns(actions.columns, actions.linked).filter((c) => !actions.hidden.includes(c.key));
  return (
    <Card className="task-scroll">
      <table className="tasktable" aria-label="Bảng task">
        <thead>
          <tr>
            {shown.map((c) => (
              <th
                key={c.key}
                scope="col"
                data-column={c.key}
                data-kind={c.custom?.kind}
                aria-sort={sort?.key === c.key ? (sort.dir === "asc" ? "ascending" : "descending") : undefined}
              >
                {c.key === "title" ? (
                  c.name
                ) : (
                  <button type="button" className="column-head" aria-haspopup="dialog" title="Tùy chọn của cột" onClick={() => onColumn(c.key)}>
                    {c.name}
                  </button>
                )}
                <button
                  type="button"
                  className="sort-btn"
                  data-dir={sort?.key === c.key ? sort.dir : undefined}
                  aria-label={`Sắp xếp theo ${c.name}`}
                  title="Sắp xếp: bấm để tăng dần, giảm dần, rồi về thứ tự mặc định"
                  onClick={() => onSort(c.key)}
                />
              </th>
            ))}
            <th scope="col">
              <span className="sr">Thao tác</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {tasks.map((t) => (
            <TaskRow key={t.id} task={t} columns={shown} actions={actions} autoEdit={t.id === fresh} />
          ))}
        </tbody>
      </table>
    </Card>
  );
}

function TaskRow({ task, columns, actions, autoEdit }: { task: Task; columns: ColumnInfo[]; actions: TaskActions; autoEdit: boolean }) {
  const confirm = useConfirm();
  const name = nameOf(task.title);
  const label = (column: string) => `${column} của ${name}`;
  const save = (patch: TaskPatch) => actions.save(task.id, patch);
  const { options } = actions;

  const builtIn: Record<string, () => ReactNode> = {
    project: () => (
      <LinkedCell label={label("Dự án")} choices={options.filter((o) => o.property === "project")} value={task.project ?? null} onSave={(project) => save({ project })} />
    ),
    goal: () => <LinkedCell label={label("Mục tiêu")} choices={choosable(options, "goal", task.project)} value={task.goal ?? null} onSave={(goal) => save({ goal })} />,
    account: () => (
      <LinkedCell label={label("Tài khoản")} choices={choosable(options, "account", task.project)} value={task.account ?? null} onSave={(account) => save({ account })} />
    ),
    fbPage: () => <LinkedCell label={label("Page")} choices={options.filter((o) => o.property === "fbPage")} value={task.fbPage ?? null} onSave={(fbPage) => save({ fbPage })} />,
    title: () => <TextCell label={label("Task name")} value={task.title} autoEdit={autoEdit} onSave={(title) => save({ title })} />,
    status: () => <SelectCell label={label("Status")} options={options} property="status" value={task.status} onSave={(status) => save({ status: status! })} />,
    tags: () => (
      <ChoiceCell
        label={label("Tags")}
        options={options}
        property="tags"
        multiple
        value={task.tags}
        onSave={(tags) => save({ tags })}
        onCreate={(n) => actions.createOption("tags", n)}
      />
    ),
    start: () => <DateCell label={label("Start date")} value={task.start} onSave={(start) => save({ start })} />,
    due: () => <DateCell label={label("Due date")} value={task.due} onSave={(due) => save({ due })} />,
    priority: () => <SelectCell label={label("Priority")} options={options} property="priority" optional value={task.priority} onSave={(priority) => save({ priority })} />,
    type: () => (
      <ChoiceCell
        label={label("Task type")}
        options={options}
        property="type"
        value={task.type ? [task.type] : []}
        onSave={([type]) => save({ type: type ?? null })}
        onCreate={(n) => actions.createOption("type", n)}
      />
    ),
    description: () => <TextCell label={label("Description")} value={task.description ?? ""} long onSave={(description) => save({ description })} />,
    effort: () => <SelectCell label={label("Effort level")} options={options} property="effort" optional value={task.effort} onSave={(effort) => save({ effort })} />,
  };

  return (
    <tr>
      {columns.map((c) => (
        <Fragment key={c.key}>{c.custom ? <CustomCell column={c.custom} task={task} actions={actions} /> : builtIn[c.key]()}</Fragment>
      ))}
      <td className="task-acts">
        <ConfirmActions
          confirm={confirm}
          question="Xóa task này? Không khôi phục được."
          deleteAriaLabel={`Xóa ${name}`}
          confirmLabel="Xóa"
          confirmAriaLabel={`Xác nhận xóa ${name}`}
          cancelLabel="Hủy"
          onConfirm={() => void actions.remove(task.id)}
        />
      </td>
    </tr>
  );
}
