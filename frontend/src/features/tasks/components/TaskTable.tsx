import { useConfirm } from "../../../shared/hooks/useConfirm";
import { Card, ConfirmActions } from "../../../shared/ui";
import type { Property, Task, TaskPatch } from "../api";
import { COLUMNS, nameOf, VALUE_COLUMNS } from "../labels";
import type { TaskActions } from "../useTasks";
import { ChoiceCell, DateCell, SelectCell, TextCell } from "./cells";

export function TaskTable({
  actions,
  tasks,
  fresh,
  onColumn,
}: {
  actions: TaskActions;
  tasks: Task[];
  fresh?: string;
  onColumn: (column: Property) => void;
}) {
  return (
    <Card className="task-scroll">
      <table className="tasktable" aria-label="Bảng task">
        <thead>
          <tr>
            {COLUMNS.map((c) => {
              const property = VALUE_COLUMNS[c];
              return (
                <th key={c} scope="col">
                  {property ? (
                    <button type="button" className="column-head" aria-haspopup="dialog" title="Sửa giá trị của cột" onClick={() => onColumn(property)}>
                      {c}
                    </button>
                  ) : (
                    c
                  )}
                </th>
              );
            })}
            <th scope="col">
              <span className="sr">Thao tác</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {tasks.map((t) => (
            <TaskRow key={t.id} task={t} actions={actions} autoEdit={t.id === fresh} />
          ))}
        </tbody>
      </table>
    </Card>
  );
}

function TaskRow({ task, actions, autoEdit }: { task: Task; actions: TaskActions; autoEdit: boolean }) {
  const confirm = useConfirm();
  const name = nameOf(task.title);
  const label = (column: string) => `${column} của ${name}`;
  const save = (patch: TaskPatch) => actions.save(task.id, patch);
  const { options } = actions;

  return (
    <tr>
      <TextCell label={label("Task name")} value={task.title} autoEdit={autoEdit} onSave={(title) => save({ title })} />
      <SelectCell label={label("Status")} options={options} property="status" value={task.status} onSave={(status) => save({ status: status! })} />
      <ChoiceCell
        label={label("Tags")}
        options={options}
        property="tags"
        multiple
        value={task.tags}
        onSave={(tags) => save({ tags })}
        onCreate={(n) => actions.createOption("tags", n)}
      />
      <DateCell label={label("Start date")} value={task.start} onSave={(start) => save({ start })} />
      <DateCell label={label("Due date")} value={task.due} onSave={(due) => save({ due })} />
      <SelectCell label={label("Priority")} options={options} property="priority" optional value={task.priority} onSave={(priority) => save({ priority })} />
      <ChoiceCell
        label={label("Task type")}
        options={options}
        property="type"
        value={task.type ? [task.type] : []}
        onSave={([type]) => save({ type: type ?? null })}
        onCreate={(n) => actions.createOption("type", n)}
      />
      <TextCell label={label("Description")} value={task.description ?? ""} long onSave={(description) => save({ description })} />
      <SelectCell label={label("Effort level")} options={options} property="effort" optional value={task.effort} onSave={(effort) => save({ effort })} />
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
