import { type FormEvent, Fragment, useCallback, useEffect, useRef, useState } from "react";
import {
  type CalendarEvent,
  type EventInput,
  type Repeat,
  LEADS,
  REPEATS,
  createEvent,
  deleteEvent,
  listUpcoming,
  updateEvent,
} from "./calendarApi";
import Dialog from "./Dialog";
import { FieldError } from "./expenseApi";
import useConfirm from "./useConfirm";

const todayInVietnam = () => new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());

/** "2026-12-10" → "Thứ Năm, 10/12/2026"; the date is already local, so no zone shifting. */
const dayLabel = (date: string) =>
  new Intl.DateTimeFormat("vi-VN", {
    weekday: "long",
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${date}T00:00:00Z`));

const repeatLabel = (repeat: Repeat) => REPEATS.find((r) => r.value === repeat)?.label ?? repeat;

const isGone = (e: unknown) => e instanceof FieldError && e.status === 404;

const leadLabel = (lead: number) => LEADS.find((l) => l.value === String(lead))?.label ?? `Trước ${lead} phút`;

export default function CalendarPage() {
  const [events, setEvents] = useState<CalendarEvent[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [adding, setAdding] = useState(false);
  // What was true when it was saved: already over, or too late to be reminded of.
  const [saved, setSaved] = useState<{ event: CalendarEvent; past: boolean; noReminder: boolean } | null>(null);

  const reload = useCallback(async () => {
    try {
      setEvents(await listUpcoming());
      setLoadError(false);
    } catch {
      setLoadError(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  const [editing, setEditing] = useState<CalendarEvent | null>(null);
  const [gone, setGone] = useState(false);

  /** Shows the list again and says what the person should know about what they just saved. */
  async function afterSave(event: CalendarEvent, replanned = true) {
    const startsAt = Date.parse(event.startsAt);
    const now = Date.now();
    // A series always has a coming time, so only a one-off can be over or too late to remind of.
    const once = event.repeat === "none";
    setGone(false);
    await reload();
    setSaved({ event, past: once && startsAt < now, noReminder: replanned && once && startsAt - event.lead * 60_000 < now });
  }

  async function afterGone() {
    setSaved(null);
    setGone(true);
    await reload();
  }

  const unlisted = saved && !loadError && events && !events.some((e) => e.id === saved.event.id);
  const days = new Map<string, CalendarEvent[]>();
  for (const e of events ?? []) days.set(e.date, [...(days.get(e.date) ?? []), e]);

  return (
    <section className="calendar" aria-busy={events === null && !loadError}>
      <div className="head">
        <h1>Lịch</h1>
        <button type="button" className="btn primary add" aria-label="Thêm sự kiện" onClick={() => setAdding(true)}>
          <span aria-hidden="true">+</span>
          <span className="add-label"> Thêm sự kiện</span>
        </button>
      </div>
      <p className="muted">Sự kiện trong 30 ngày tới, theo giờ Việt Nam.</p>

      {/* Say why a saved event is not listed, or that nothing will remind of it. */}
      {saved && (unlisted || saved.noReminder) && (
        <p role="status" className="muted">
          Đã lưu "{saved.event.title}" ({dayLabel(saved.event.date)}, {saved.event.time}).
          {unlisted && (saved.past ? " Sự kiện đã qua nên không hiện ở đây." : " Sự kiện nằm ngoài 30 ngày tới nên chưa hiện ở đây.")}
          {saved.noReminder && " Giờ nhắc đã qua nên sẽ không có nhắc."}
        </p>
      )}

      {gone && (
        <p role="status" className="muted">
          Sự kiện này không còn nữa. Danh sách đã được nạp lại.
        </p>
      )}

      {loadError && (
        <div className="banner" role="alert">
          <span>Không tải được lịch, hãy thử lại.</span>
          <button type="button" className="btn" onClick={() => void reload()}>
            Thử lại
          </button>
        </div>
      )}

      {events === null ? (
        !loadError && <div className="card skel" />
      ) : events.length === 0 ? (
        <div className="card empty">
          <p>Chưa có sự kiện nào trong 30 ngày tới.</p>
          <button type="button" className="btn primary" onClick={() => setAdding(true)}>
            Thêm sự kiện
          </button>
        </div>
      ) : (
        [...days].map(([date, list]) => (
          <div className="card day" key={date}>
            <h3>{dayLabel(date)}</h3>
            <ul aria-label={dayLabel(date)} className="events">
              {list.map((e) => (
                <EventRow
                  key={e.id}
                  event={e}
                  onEdit={() => setEditing(e)}
                  onDeleted={async () => {
                    setSaved(null);
                    setGone(false);
                    await reload();
                  }}
                  onGone={afterGone}
                />
              ))}
            </ul>
          </div>
        ))
      )}

      {adding && (
        <Dialog title="Thêm sự kiện" onClose={() => setAdding(false)}>
          <EventForm
            label="Thêm sự kiện"
            submitLabel="Lưu sự kiện"
            onCancel={() => setAdding(false)}
            onSubmit={async (input) => {
              const created = await createEvent(input);
              setAdding(false);
              await afterSave(created);
            }}
          />
        </Dialog>
      )}

      {editing && (
        <Dialog title="Sửa sự kiện" onClose={() => setEditing(null)}>
          <EventForm
            label="Sửa sự kiện"
            submitLabel="Lưu thay đổi"
            initial={editing}
            onCancel={() => setEditing(null)}
            onSubmit={async (input) => {
              let updated: CalendarEvent;
              try {
                updated = await updateEvent(editing.id, input);
              } catch (e) {
                if (!isGone(e)) throw e;
                setEditing(null);
                await afterGone();
                return;
              }
              // Changing only words leaves the reminders as they were, so nothing to warn about.
              const replanned =
                input.date !== editing.startDate || input.time !== editing.time ||
                input.lead !== String(editing.lead) || input.repeat !== editing.repeat;
              setEditing(null);
              await afterSave(updated, replanned);
            }}
          />
        </Dialog>
      )}
    </section>
  );
}

function EventRow({
  event: e,
  onEdit,
  onDeleted,
  onGone,
}: {
  event: CalendarEvent;
  onEdit: () => void;
  onDeleted: () => Promise<void>;
  onGone: () => Promise<void>;
}) {
  const confirm = useConfirm();
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  function cancel() {
    setError(null);
    confirm.cancel();
  }

  async function remove() {
    if (sending) return;
    setSending(true);
    setError(null);
    try {
      await deleteEvent(e.id);
      await onDeleted();
    } catch (err) {
      if (isGone(err)) await onGone();
      else setError(err instanceof FieldError ? err.message : "Không xóa được, hãy thử lại.");
      setSending(false);
    }
  }

  return (
    <li>
      <span className="event-time">{e.time}</span>
      <span className="event-what">
        <strong>{e.title}</strong>
        {e.note && <span className="muted">{e.note}</span>}
      </span>
      <span className="muted event-lead">
        {e.repeat !== "none" && `${repeatLabel(e.repeat)} · `}Nhắc: {leadLabel(e.lead).toLowerCase()}
      </span>
      <span className="event-acts" onKeyDown={(k) => k.key === "Escape" && confirm.asking && cancel()}>
        {confirm.asking ? (
          <Fragment key="ask">
            <span className="ask">
              {e.repeat === "none" ? "Xóa sự kiện này?" : "Xóa cả chuỗi lặp này?"} Không khôi phục được.
            </span>
            <button type="button" className="btn danger" aria-label={`Xác nhận xóa ${e.title}`} disabled={sending} onClick={() => void remove()}>
              Xác nhận xóa
            </button>
            <button type="button" className="btn ghost" autoFocus onClick={cancel}>
              Hủy xóa
            </button>
          </Fragment>
        ) : (
          <Fragment key="idle">
            <button type="button" className="btn ghost" aria-label={`Sửa ${e.title}`} onClick={onEdit}>
              Sửa
            </button>
            <button type="button" className="btn ghost" aria-label={`Xóa ${e.title}`} autoFocus={confirm.cancelled} onClick={confirm.ask}>
              Xóa
            </button>
          </Fragment>
        )}
      </span>
      {error && (
        <p role="alert" className="err event-err">
          {error}
        </p>
      )}
    </li>
  );
}

function EventForm({
  label,
  submitLabel,
  initial,
  onSubmit,
  onCancel,
}: {
  label: string;
  submitLabel: string;
  initial?: CalendarEvent;
  onSubmit: (input: EventInput) => Promise<void>;
  onCancel: () => void;
}) {
  // Editing a series edits all of it, so the date shown is its first one, not the row that was pressed.
  const [input, setInput] = useState<EventInput>(() => ({
    title: initial?.title ?? "",
    date: initial?.startDate ?? todayInVietnam(),
    time: initial?.time ?? "",
    note: initial?.note ?? "",
    lead: initial ? String(initial.lead) : "10",
    repeat: initial?.repeat ?? "none",
  }));
  const [error, setError] = useState<FieldError | null>(null);
  const [sending, setSending] = useState(false);
  const form = useRef<HTMLFormElement>(null);
  useEffect(() => {
    form.current?.querySelector<HTMLElement>("[aria-invalid]")?.focus();
  }, [error]);
  const set = (patch: Partial<EventInput>) => setInput((v) => ({ ...v, ...patch }));

  async function submit(ev: FormEvent) {
    ev.preventDefault();
    if (sending) return;
    setSending(true);
    try {
      await onSubmit(input);
    } catch (e) {
      setError(e instanceof FieldError ? e : new FieldError(undefined, "Có lỗi xảy ra, hãy thử lại."));
      setSending(false);
    }
  }

  const fieldError = (field: string) =>
    error?.field === field && (
      <p id={`event-${field}-error`} role="alert" className="err">
        {error.message}
      </p>
    );
  const described = (field: string) => (error?.field === field ? `event-${field}-error` : undefined);
  const invalid = (field: string) => error?.field === field || undefined;

  return (
    <form ref={form} onSubmit={submit} aria-label={label} noValidate>
      {initial && initial.repeat !== "none" && <p className="muted">Thay đổi áp dụng cho cả chuỗi lặp.</p>}
      <div className="field">
        <label htmlFor="event-title">Tên sự kiện</label>
        <input id="event-title" className="input" data-autofocus value={input.title} aria-invalid={invalid("title")} aria-describedby={described("title")}
          onChange={(e) => set({ title: e.target.value })} />
        {fieldError("title")}
      </div>
      <div className="field">
        <label htmlFor="event-date">{input.repeat === "none" ? "Ngày" : "Ngày bắt đầu"}</label>
        <input id="event-date" className="input" type="date" value={input.date} aria-invalid={invalid("date")} aria-describedby={described("date")}
          onChange={(e) => set({ date: e.target.value })} />
        {fieldError("date")}
      </div>
      <div className="field">
        <label htmlFor="event-time">Giờ</label>
        <input id="event-time" className="input" type="time" value={input.time} aria-invalid={invalid("time")} aria-describedby={described("time")}
          onChange={(e) => set({ time: e.target.value })} />
        {fieldError("time")}
      </div>
      <div className="field">
        <label htmlFor="event-repeat">Lặp</label>
        <select id="event-repeat" className="input" value={input.repeat} aria-invalid={invalid("repeat")} aria-describedby={described("repeat")}
          onChange={(e) => set({ repeat: e.target.value as Repeat })}>
          {REPEATS.map((r) => (
            <option key={r.value} value={r.value}>
              {r.label}
            </option>
          ))}
        </select>
        {fieldError("repeat")}
      </div>
      <div className="field">
        <label htmlFor="event-lead">Nhắc</label>
        <select id="event-lead" className="input" value={input.lead} aria-invalid={invalid("lead")} aria-describedby={described("lead")} onChange={(e) => set({ lead: e.target.value })}>
          {LEADS.map((l) => (
            <option key={l.value} value={l.value}>
              {l.label}
            </option>
          ))}
        </select>
        {fieldError("lead")}
        <p className="muted hint">
          {input.repeat === "none"
            ? "Nếu giờ nhắc đã qua thì sự kiện vẫn được lưu nhưng không nhắc."
            : "Lần nào đã qua giờ nhắc thì bỏ, nhắc từ lần kế."}
        </p>
      </div>
      <div className="field">
        <label htmlFor="event-note">Ghi chú (không bắt buộc)</label>
        <textarea id="event-note" className="input" rows={3} value={input.note} aria-invalid={invalid("note")} aria-describedby={described("note")}
          onChange={(e) => set({ note: e.target.value })} />
        {fieldError("note")}
      </div>
      {error && !error.field && (
        <p role="alert" className="err">
          {error.message}
        </p>
      )}
      <div className="form-actions">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Hủy
        </button>
        <button type="submit" className="btn primary" disabled={sending}>
          {submitLabel}
        </button>
      </div>
    </form>
  );
}
