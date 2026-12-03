import { type FormEvent, Fragment, useCallback, useEffect, useState } from "react";
import AmountDialog from "./AmountDialog";
import AmountPreview from "./AmountPreview";
import Dialog from "./Dialog";
import {
  FieldError,
  type Goal,
  type GoalDraft,
  addDeposit,
  createGoal,
  deleteDeposit,
  deleteGoal,
  listGoals,
  updateDeposit,
  updateGoal,
} from "./expenseApi";
import useConfirm from "./useConfirm";

const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
const money = (amount: string) => `${vnd.format(Number(amount))} ₫`;
const plain = (amount: string) => amount.replace(/\.00$/, "");
const dmy = (iso: string) => iso.split("-").reverse().join("/");

type Dlg =
  | { kind: "goal"; goal?: Goal }
  | { kind: "deposit"; goal: Goal; deposit?: Goal["deposits"][number] }
  | null;

/** The "Mục tiêu" tab: savings goals with the amounts the owner sets aside. */
export default function GoalsPanel() {
  const [goals, setGoals] = useState<Goal[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [dialog, setDialog] = useState<Dlg>(null);

  const reload = useCallback(async () => {
    try {
      setGoals(await listGoals());
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  /** Runs a delete; the list is reloaded either way, and a failure or an already gone item is said. */
  async function run(change: () => Promise<unknown>) {
    try {
      await change();
      setNotice(null);
    } catch (err) {
      if (err instanceof FieldError && err.status === 404) {
        setNotice("Mục tiêu hoặc khoản này không còn nữa; danh sách đã được nạp lại.");
      } else {
        setNotice("Không xóa được, hãy thử lại.");
      }
    } finally {
      await reload();
    }
  }

  return (
    <div className="goals">
      <div className="row head-row">
        <h2>Mục tiêu tiết kiệm</h2>
        <button type="button" className="btn primary" onClick={() => setDialog({ kind: "goal" })}>
          Tạo mục tiêu
        </button>
      </div>
      {loadError && (
        <div className="banner" role="alert">
          <span>Không tải được mục tiêu, hãy thử lại.</span>
          <button type="button" className="btn" onClick={() => void reload()}>
            Thử lại
          </button>
        </div>
      )}
      {notice && (
        <p className="banner" role="alert">
          {notice}
        </p>
      )}
      {goals === null ? (
        !loadError && <div className="card skel" aria-hidden="true" />
      ) : goals.length === 0 ? (
        <div className="card empty">
          <p>Chưa có mục tiêu nào.</p>
          <button type="button" className="btn primary" onClick={() => setDialog({ kind: "goal" })}>
            Tạo mục tiêu đầu tiên
          </button>
        </div>
      ) : (
        <ul className="goal-list" aria-label="Các mục tiêu">
          {goals.map((g) => (
            <GoalCard
              key={g.id}
              goal={g}
              onEdit={() => setDialog({ kind: "goal", goal: g })}
              onAdd={() => setDialog({ kind: "deposit", goal: g })}
              onEditDeposit={(deposit) => setDialog({ kind: "deposit", goal: g, deposit })}
              onDeleteDeposit={(id) => run(() => deleteDeposit(g.id, id))}
              onDelete={() => run(() => deleteGoal(g.id))}
            />
          ))}
        </ul>
      )}

      {dialog?.kind === "goal" && (
        <Dialog title={dialog.goal ? "Sửa mục tiêu" : "Tạo mục tiêu"} onClose={() => setDialog(null)}>
          <GoalForm
            initial={dialog.goal}
            onCancel={() => setDialog(null)}
            onSubmit={async (draft) => {
              const goal = dialog.goal;
              await (goal ? updateGoal(goal.id, draft) : createGoal(draft));
              setDialog(null);
              setNotice(null);
              await reload();
            }}
            onGone={async () => {
              setDialog(null);
              setNotice("Mục tiêu này không còn nữa; danh sách đã được nạp lại.");
              await reload();
            }}
          />
        </Dialog>
      )}
      {dialog?.kind === "deposit" && (
        <AmountDialog
          title={dialog.deposit ? "Sửa khoản đã dành" : "Thêm tiền đã dành"}
          label="Số tiền"
          initial={dialog.deposit ? plain(dialog.deposit.amount) : ""}
          submitLabel={dialog.deposit ? "Lưu" : "Thêm"}
          onClose={() => setDialog(null)}
          onSubmit={async (amount) => {
            const { goal, deposit } = dialog;
            try {
              await (deposit ? updateDeposit(goal.id, deposit.id, amount) : addDeposit(goal.id, amount));
              setNotice(null);
            } catch (err) {
              if (err instanceof FieldError && err.status === 404) {
                setNotice("Mục tiêu hoặc khoản này không còn nữa; danh sách đã được nạp lại.");
              } else {
                throw err;
              }
            }
            await reload();
          }}
        />
      )}
    </div>
  );
}

function GoalCard({
  goal,
  onEdit,
  onAdd,
  onEditDeposit,
  onDeleteDeposit,
  onDelete,
}: {
  goal: Goal;
  onEdit: () => void;
  onAdd: () => void;
  onEditDeposit: (deposit: Goal["deposits"][number]) => void;
  onDeleteDeposit: (id: string) => Promise<void>;
  onDelete: () => Promise<void>;
}) {
  const confirm = useConfirm();
  return (
    <li className="card goal">
      <div className="row">
        <h3>
          {goal.name}
          {goal.completed && <span className="badge income">Hoàn thành</span>}
        </h3>
        <span className="hint">{goal.deadline ? `Hạn ${dmy(goal.deadline)}` : "Không có hạn"}</span>
      </div>
      <p className="money">
        {money(goal.saved)} / {money(goal.target)} · {goal.percent}%
        {!goal.completed && <> · còn thiếu {money(goal.remaining)}</>}
      </p>
      <div className="track" aria-hidden="true">
        <div className="fill income" style={{ width: `${Math.min(goal.percent, 100)}%` }} />
      </div>
      {goal.deposits.length > 0 && (
        <ul className="deposits" aria-label={`Các khoản đã dành cho ${goal.name}`}>
          {goal.deposits.map((d) => (
            <DepositRow key={d.id} deposit={d} onEdit={() => onEditDeposit(d)} onDelete={() => onDeleteDeposit(d.id)} />
          ))}
        </ul>
      )}
      <div className="foot">
        {confirm.asking ? (
          <Fragment key="ask">
            <span>Xóa mục tiêu và mọi khoản đã dành? Không khôi phục được.</span>
            <button type="button" className="btn ghost" autoFocus onClick={confirm.cancel}>
              Hủy
            </button>
            <button type="button" className="btn danger" onClick={() => void onDelete()}>
              Xóa hẳn
            </button>
          </Fragment>
        ) : (
          <Fragment key="idle">
            <button type="button" className="btn" onClick={onAdd}>
              Thêm tiền đã dành
            </button>
            <button type="button" className="btn ghost" onClick={onEdit}>
              Sửa mục tiêu
            </button>
            <button type="button" className="btn ghost" autoFocus={confirm.cancelled} onClick={confirm.ask}>
              Xóa mục tiêu
            </button>
          </Fragment>
        )}
      </div>
    </li>
  );
}

function DepositRow({ deposit: d, onEdit, onDelete }: { deposit: Goal["deposits"][number]; onEdit: () => void; onDelete: () => Promise<void> }) {
  const confirm = useConfirm();
  return (
    <li>
      <span>
        {money(d.amount)} <span className="hint">{new Date(d.createdAt).toLocaleDateString("vi-VN")}</span>
      </span>
      <span className="actions">
        {confirm.asking ? (
          <Fragment key="ask">
            <span className="muted">Xóa khoản này? Không khôi phục được.</span>
            <button type="button" className="btn ghost" autoFocus onClick={confirm.cancel}>
              Hủy
            </button>
            <button type="button" className="btn danger" aria-label={`Xác nhận xóa khoản ${money(d.amount)}`} onClick={() => void onDelete()}>
              Xóa hẳn
            </button>
          </Fragment>
        ) : (
          <Fragment key="idle">
            <button type="button" className="btn ghost" aria-label={`Sửa khoản ${money(d.amount)}`} onClick={onEdit}>
              Sửa
            </button>
            <button type="button" className="btn ghost" aria-label={`Xóa khoản ${money(d.amount)}`} autoFocus={confirm.cancelled} onClick={confirm.ask}>
              Xóa
            </button>
          </Fragment>
        )}
      </span>
    </li>
  );
}

function GoalForm({
  initial,
  onSubmit,
  onCancel,
  onGone,
}: {
  initial?: Goal;
  onSubmit: (draft: GoalDraft) => Promise<void>;
  onCancel: () => void;
  onGone: () => Promise<void>;
}) {
  const [name, setName] = useState(initial?.name ?? "");
  const [target, setTarget] = useState(initial ? plain(initial.target) : "");
  const [deadline, setDeadline] = useState(initial?.deadline ?? "");
  const [error, setError] = useState<{ field?: string; message: string } | null>(null);
  const [sending, setSending] = useState(false);

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    setSending(true);
    setError(null);
    try {
      await onSubmit({ name, target: target.trim(), deadline });
    } catch (err) {
      if (err instanceof FieldError && err.status === 404) await onGone();
      else setError(err instanceof FieldError ? { field: err.field, message: err.message } : { message: "Không lưu được, hãy thử lại." });
    } finally {
      setSending(false);
    }
  }

  const fieldError = (field: string) =>
    error?.field === field && (
      <p role="alert" className="err">
        {error.message}
      </p>
    );

  return (
    <form onSubmit={submit} aria-label={initial ? "Sửa mục tiêu" : "Tạo mục tiêu"}>
      <div className="field">
        <label htmlFor="goal-name">Tên mục tiêu</label>
        <input id="goal-name" className="input" data-autofocus value={name} aria-invalid={error?.field === "name" ? true : undefined} onChange={(e) => setName(e.target.value)} />
        {fieldError("name")}
      </div>
      <div className="field">
        <label htmlFor="goal-target">Số tiền cần đạt</label>
        <input id="goal-target" className="input money" inputMode="decimal" autoComplete="off" value={target} aria-invalid={error?.field === "target" ? true : undefined} onChange={(e) => setTarget(e.target.value)} />
        <AmountPreview value={target} />
        {fieldError("target")}
      </div>
      <div className="field">
        <label htmlFor="goal-deadline">Hạn</label>
        <input id="goal-deadline" className="input" type="date" value={deadline} onChange={(e) => setDeadline(e.target.value)} />
        <p className="hint">Không bắt buộc.</p>
        {fieldError("deadline")}
      </div>
      {error && !error.field && (
        <p role="alert" className="err">
          {error.message}
        </p>
      )}
      <div className="foot">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Hủy
        </button>
        <button type="submit" className="btn primary" disabled={sending}>
          {initial ? "Lưu" : "Tạo mục tiêu"}
        </button>
      </div>
    </form>
  );
}
