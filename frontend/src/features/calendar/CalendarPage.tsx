import { useState } from "react";
import { isGone } from "../../shared/api";
import { useResource } from "../../shared/hooks/useResource";
import { Card, Dialog, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { type CalendarEvent, createEvent, type EventInput, listUpcoming, updateEvent } from "./api";
import { EventForm } from "./components/EventForm";
import { EventRow } from "./components/EventRow";
import { SavedNotice, type Saved } from "./components/SavedNotice";
import { dayLabel } from "./labels";
import "./calendar.css";

export function CalendarPage() {
  const { data: events, loadError, reload, loading } = useResource(listUpcoming);
  const [adding, setAdding] = useState(false);
  const [editing, setEditing] = useState<CalendarEvent | null>(null);
  const [saved, setSaved] = useState<Saved | null>(null);
  const [gone, setGone] = useState(false);
  const add = () => setAdding(true);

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

  async function afterDelete() {
    setSaved(null);
    setGone(false);
    await reload();
  }

  async function saveEdit(before: CalendarEvent, input: EventInput) {
    let updated: CalendarEvent;
    try {
      updated = await updateEvent(before.id, input);
    } catch (e) {
      if (!isGone(e)) throw e;
      setEditing(null);
      await afterGone();
      return;
    }
    // Changing only words leaves the reminders as they were, so nothing to warn about.
    const replanned =
      input.date !== before.startDate || input.time !== before.time || input.lead !== String(before.lead) || input.repeat !== before.repeat;
    setEditing(null);
    await afterSave(updated, replanned);
  }

  const unlisted = !!saved && !loadError && !!events && !events.some((e) => e.id === saved.event.id);
  const days = new Map<string, CalendarEvent[]>();
  for (const e of events ?? []) days.set(e.date, [...(days.get(e.date) ?? []), e]);

  return (
    <section className="calendar" aria-busy={loading}>
      <PageHeader title="Lịch" action={{ label: "Thêm sự kiện", onClick: add }} />
      <p className="muted">Sự kiện trong 30 ngày tới, theo giờ Việt Nam.</p>

      {saved && <SavedNotice saved={saved} unlisted={unlisted} />}
      {gone && (
        <p role="status" className="muted">
          Sự kiện này không còn nữa. Danh sách đã được nạp lại.
        </p>
      )}
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được lịch, hãy thử lại.</ErrorBanner>}

      {events === null ? (
        !loadError && <Skeleton />
      ) : events.length === 0 ? (
        <EmptyState message="Chưa có sự kiện nào trong 30 ngày tới." action={{ label: "Thêm sự kiện", onClick: add }} />
      ) : (
        [...days].map(([date, list]) => (
          <Card className="day" key={date}>
            <h3>{dayLabel(date)}</h3>
            <ul aria-label={dayLabel(date)} className="events">
              {list.map((e) => (
                <EventRow key={e.id} event={e} onEdit={() => setEditing(e)} onDeleted={afterDelete} onGone={afterGone} />
              ))}
            </ul>
          </Card>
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
          <EventForm label="Sửa sự kiện" submitLabel="Lưu thay đổi" initial={editing} onCancel={() => setEditing(null)} onSubmit={(input) => saveEdit(editing, input)} />
        </Dialog>
      )}
    </section>
  );
}
