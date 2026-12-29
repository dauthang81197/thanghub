import { type FormEvent, useState } from "react";
import { useConfirm } from "../../../shared/hooks/useConfirm";
import { useSubmit } from "../../../shared/hooks/useSubmit";
import { FieldError } from "../../../shared/api";
import { ChoiceField, ConfirmActions, FormActions, FormError, SelectField, TextField } from "../../../shared/ui";
import type { Column, Task, TaskPatch } from "../api";
import { choicesOf, nameOf, showWhen, whenOf } from "../labels";
import { choosable, LINK_NAMES } from "../links";
import { NOT_SENT, type TaskActions } from "../useTasks";
import { CustomField, type Draft, draftOf, valueOf } from "./CustomField";

const FIELDS = ["title", "description", "status", "priority", "effort", "type", "tags", "start", "due", "project", "goal", "account", "fbPage"];

/** Every column of one task, for the phone and for a task opened from elsewhere. Only what was changed is sent. */
export function TaskForm({ task, actions, onClose }: { task: Task; actions: TaskActions; onClose: () => void }) {
  const [initial] = useState(task);
  const [title, setTitle] = useState(task.title);
  const [description, setDescription] = useState(task.description ?? "");
  const [status, setStatus] = useState(task.status);
  const [priority, setPriority] = useState(task.priority ?? "");
  const [effort, setEffort] = useState(task.effort ?? "");
  const [type, setType] = useState(task.type ? [task.type] : []);
  const [tags, setTags] = useState(task.tags);
  const [startDate, setStartDate] = useState(task.start?.date ?? "");
  const [startTime, setStartTime] = useState(task.start?.time ?? "");
  const [dueDate, setDueDate] = useState(task.due?.date ?? "");
  const [dueTime, setDueTime] = useState(task.due?.time ?? "");
  const [drafts, setDrafts] = useState<Record<string, Draft>>({});
  const [project, setProject] = useState(task.project ?? "");
  const [goal, setGoal] = useState(task.goal ?? "");
  const [account, setAccount] = useState(task.account ?? "");
  const [fbPage, setFbPage] = useState(task.fbPage ?? "");
  const form = useSubmit(NOT_SENT);
  const confirm = useConfirm();
  const { options } = actions;
  const list = (property: "priority" | "effort") => [{ value: "", label: "—" }, ...choicesOf(options, property)];
  const shown = (key: string) => !actions.hidden.includes(key);
  const added = actions.columns.filter((c) => shown(c.id));
  const draft = (column: Column) => drafts[column.id] ?? draftOf(column, initial.values?.[column.id]);
  const known = [...FIELDS, ...added.map((c) => `values.${c.id}`)].filter((f) => f === "title" || shown(f.replace("values.", "")));

  function changes(): TaskPatch {
    const patch: TaskPatch = {};
    const start = whenOf(startDate, startTime);
    const due = whenOf(dueDate, dueTime);
    if (title.trim() !== initial.title) patch.title = title;
    if (project !== (initial.project ?? "")) patch.project = project || null;
    if (goal !== (initial.goal ?? "")) patch.goal = goal || null;
    if (account !== (initial.account ?? "")) patch.account = account || null;
    if (fbPage !== (initial.fbPage ?? "")) patch.fbPage = fbPage || null;
    if (description.trim() !== (initial.description ?? "")) patch.description = description;
    if (status !== initial.status) patch.status = status;
    if (priority !== (initial.priority ?? "")) patch.priority = priority || null;
    if (effort !== (initial.effort ?? "")) patch.effort = effort || null;
    if ((type[0] ?? null) !== initial.type) patch.type = type[0] ?? null;
    if ([...tags].sort().join() !== [...initial.tags].sort().join()) patch.tags = tags;
    if (showWhen(start) !== showWhen(initial.start)) patch.start = start;
    if (showWhen(due) !== showWhen(initial.due)) patch.due = due;
    for (const column of added) {
      const typed = drafts[column.id];
      if (typed !== undefined && JSON.stringify(typed) !== JSON.stringify(draftOf(column, initial.values?.[column.id]))) {
        patch.values = { ...patch.values, [column.id]: valueOf(column, typed) };
      }
    }
    return patch;
  }

  function submit(e: FormEvent) {
    e.preventDefault();
    // A half-typed date or time reads as empty, which would silently clear what is stored.
    const half = [...(e.currentTarget as HTMLFormElement).querySelectorAll("input")].find((i) => i.validity.badInput);
    void form.run(async () => {
      if (half) throw new FieldError(half.closest("[data-field]")?.getAttribute("data-field") ?? undefined, "Ngày giờ chưa nhập đủ");
      const patch = changes();
      if (Object.keys(patch).length > 0) await actions.save(task.id, patch);
      onClose();
    });
  }

  return (
    <form aria-label="Sửa task" onSubmit={submit} noValidate>
      <TextField label="Task name" error={form.errorFor("title")} value={title} onValueChange={setTitle} autoFocusInDialog />
      {shown("status") && <SelectField label="Status" error={form.errorFor("status")} options={choicesOf(options, "status")} value={status} onValueChange={setStatus} />}
      {actions.linked.includes("project") && shown("project") && (
        <SelectField
          label={LINK_NAMES.project}
          error={form.errorFor("project")}
          options={[{ value: "", label: "—" }, ...choicesOf(options, "project")]}
          value={project}
          onValueChange={(next) => {
            setProject(next);
            setGoal("");
            setAccount("");
          }}
        />
      )}
      {(["goal", "account"] as const).map(
        (key) =>
          actions.linked.includes(key) &&
          shown(key) && (
            <SelectField
              key={key}
              label={LINK_NAMES[key]}
              error={form.errorFor(key)}
              options={[{ value: "", label: "—" }, ...choosable(options, key, project).map((o) => ({ value: o.id, label: o.name }))]}
              value={key === "goal" ? goal : account}
              onValueChange={key === "goal" ? setGoal : setAccount}
            />
          ),
      )}
      {actions.linked.includes("fbPage") && shown("fbPage") && (
        <SelectField
          label={LINK_NAMES.fbPage}
          error={form.errorFor("fbPage")}
          options={[{ value: "", label: "—" }, ...choicesOf(options, "fbPage")]}
          value={fbPage}
          onValueChange={setFbPage}
        />
      )}
      {shown("tags") && (
        <ChoiceField label="Tags" error={form.errorFor("tags")} multiple options={choicesOf(options, "tags")} value={tags} onValueChange={setTags} onCreate={(n) => actions.createOption("tags", n)} />
      )}
      {shown("start") && (
        <div className="date-pair" data-field="start">
          <TextField error={form.errorFor("start")} label="Start date" type="date" value={startDate} onValueChange={setStartDate} />
          <TextField label="Giờ bắt đầu" type="time" value={startTime} onValueChange={setStartTime} />
        </div>
      )}
      {shown("due") && (
        <div className="date-pair" data-field="due">
          <TextField error={form.errorFor("due")} label="Due date" type="date" value={dueDate} onValueChange={setDueDate} />
          <TextField label="Giờ hạn" type="time" value={dueTime} onValueChange={setDueTime} />
        </div>
      )}
      {shown("priority") && <SelectField label="Priority" error={form.errorFor("priority")} options={list("priority")} value={priority} onValueChange={setPriority} />}
      {shown("type") && (
        <ChoiceField label="Task type" error={form.errorFor("type")} options={choicesOf(options, "type")} value={type} onValueChange={setType} onCreate={(n) => actions.createOption("type", n)} />
      )}
      {shown("description") && <TextField label="Description" error={form.errorFor("description")} rows={4} value={description} onValueChange={setDescription} />}
      {shown("effort") && <SelectField label="Effort level" error={form.errorFor("effort")} options={list("effort")} value={effort} onValueChange={setEffort} />}
      {added.map((c) => (
        <CustomField
          key={c.id}
          column={c}
          draft={draft(c)}
          stored={task.values?.[c.id]}
          error={form.errorFor(`values.${c.id}`)}
          onChange={(next) => setDrafts((all) => ({ ...all, [c.id]: next }))}
          actions={actions}
        />
      ))}
      {/* A reason that belongs to no input here, such as a value deleted while saving, still has to be told. */}
      <FormError message={form.error && !known.includes(form.error.field ?? "") ? form.error.message : undefined} />
      <div className="task-form-delete">
        <ConfirmActions
          confirm={confirm}
          question="Xóa task này? Không khôi phục được."
          deleteLabel="Xóa task"
          deleteAriaLabel={`Xóa ${nameOf(task.title)}`}
          confirmLabel="Xóa"
          confirmAriaLabel={`Xác nhận xóa ${nameOf(task.title)}`}
          cancelLabel="Giữ lại"
          onConfirm={() => void actions.remove(task.id).then((done) => (done ? onClose() : confirm.cancel()))}
        />
      </div>
      <FormActions onCancel={onClose} submitLabel="Lưu" sending={form.sending} />
    </form>
  );
}
