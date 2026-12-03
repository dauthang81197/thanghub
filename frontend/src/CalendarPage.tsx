import { type FormEvent, useCallback, useEffect, useState } from "react";
import { type CalendarEvent, type EventInput, LEADS, createEvent, listUpcoming } from "./calendarApi";
import Dialog from "./Dialog";
import { FieldError } from "./expenseApi";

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

const leadLabel = (lead: number) => LEADS.find((l) => l.value === String(lead))?.label ?? `Trước ${lead} phút`;

export default function CalendarPage() {
  const [events, setEvents] = useState<CalendarEvent[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [adding, setAdding] = useState(false);
  const [saved, setSaved] = useState<CalendarEvent | null>(null);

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

  const days = new Map<string, CalendarEvent[]>();
  for (const e of events ?? []) days.set(e.date, [...(days.get(e.date) ?? []), e]);

  return (
    <section className="expense calendar" aria-busy={events === null && !loadError}>
      <div className="head">
        <h1>Lịch</h1>
        <button type="button" className="btn primary add" onClick={() => setAdding(true)}>
          <span aria-hidden="true">+</span>
          <span className="add-label"> Thêm sự kiện</span>
        </button>
      </div>
      <p className="muted">Sự kiện trong 30 ngày tới, theo giờ Việt Nam.</p>

      {/* An event past the 30 days, or already over, is saved but not listed; say so. */}
      {saved && events && !events.some((e) => e.id === saved.id) && (
        <p role="status" className="muted">
          Đã lưu "{saved.title}" ({dayLabel(saved.date)}, {saved.time}). Sự kiện nằm ngoài 30 ngày tới nên chưa hiện ở đây.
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
                <li key={e.id}>
                  <span className="event-time">{e.time}</span>
                  <span className="event-what">
                    <strong>{e.title}</strong>
                    {e.note && <span className="muted">{e.note}</span>}
                  </span>
                  <span className="muted event-lead">Nhắc: {leadLabel(e.lead).toLowerCase()}</span>
                </li>
              ))}
            </ul>
          </div>
        ))
      )}

      {adding && (
        <Dialog title="Thêm sự kiện" onClose={() => setAdding(false)}>
          <EventForm
            onCancel={() => setAdding(false)}
            onSubmit={async (input) => {
              const created = await createEvent(input);
              setAdding(false);
              await reload();
              setSaved(created);
            }}
          />
        </Dialog>
      )}
    </section>
  );
}

function EventForm({ onSubmit, onCancel }: { onSubmit: (input: EventInput) => Promise<void>; onCancel: () => void }) {
  const [input, setInput] = useState<EventInput>(() => ({
    title: "",
    date: todayInVietnam(),
    time: "",
    note: "",
    lead: "10",
  }));
  const [error, setError] = useState<FieldError | null>(null);
  const [sending, setSending] = useState(false);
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
      <p role="alert" className="err">
        {error.message}
      </p>
    );
  const invalid = (field: string) => error?.field === field || undefined;

  return (
    <form onSubmit={submit} aria-label="Thêm sự kiện" noValidate>
      <div className="field">
        <label htmlFor="event-title">Tên sự kiện</label>
        <input id="event-title" className="input" data-autofocus value={input.title} aria-invalid={invalid("title")}
          onChange={(e) => set({ title: e.target.value })} />
        {fieldError("title")}
      </div>
      <div className="field">
        <label htmlFor="event-date">Ngày</label>
        <input id="event-date" className="input" type="date" value={input.date} aria-invalid={invalid("date")}
          onChange={(e) => set({ date: e.target.value })} />
        {fieldError("date")}
      </div>
      <div className="field">
        <label htmlFor="event-time">Giờ</label>
        <input id="event-time" className="input" type="time" value={input.time} aria-invalid={invalid("time")}
          onChange={(e) => set({ time: e.target.value })} />
        {fieldError("time")}
      </div>
      <div className="field">
        <label htmlFor="event-lead">Nhắc</label>
        <select id="event-lead" className="input" value={input.lead} onChange={(e) => set({ lead: e.target.value })}>
          {LEADS.map((l) => (
            <option key={l.value} value={l.value}>
              {l.label}
            </option>
          ))}
        </select>
        {fieldError("lead")}
        <p className="muted hint">Nếu giờ nhắc đã qua thì sự kiện vẫn được lưu nhưng không nhắc.</p>
      </div>
      <div className="field">
        <label htmlFor="event-note">Ghi chú (không bắt buộc)</label>
        <textarea id="event-note" className="input" rows={3} value={input.note} aria-invalid={invalid("note")}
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
          Lưu sự kiện
        </button>
      </div>
    </form>
  );
}
