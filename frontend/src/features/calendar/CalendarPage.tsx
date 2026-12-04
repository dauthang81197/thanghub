import { useCallback, useEffect, useRef, useState } from "react";
import { isGone } from "../../shared/api";
import { useIsPhone } from "../../shared/hooks/useIsPhone";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, Dialog, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { type CalendarEvent, createEvent, type EventInput, listEvents, updateEvent } from "./api";
import { EventForm } from "./components/EventForm";
import { EventRow } from "./components/EventRow";
import { ItemList } from "./components/ItemList";
import { MonthGrid } from "./components/MonthGrid";
import { NewTaskForm } from "./components/NewTaskForm";
import { SavedNotice, type Saved } from "./components/SavedNotice";
import { dayLabel, todayInVietnam } from "./labels";
import { addMonths, byDay, type Item, monthLabel, monthOf, pressing, weeksOf } from "./month";
import type { TaskSource } from "./tasks";
import "./calendar.css";

/** The one dialog that can be open. */
type Open =
  | { kind: "day"; date: string }
  | { kind: "newEvent"; date?: string }
  | { kind: "newTask"; date: string }
  | { kind: "event"; event: CalendarEvent }
  | { kind: "editEvent"; event: CalendarEvent }
  | { kind: "tasks"; which: "today" | "overdue" };

const TASK_LISTS = { today: "Task đến hạn hôm nay", overdue: "Task quá hạn" };

/** The month and day looked at, kept with this entry of the browser's history so that Back returns to them. */
function remembered(today: string) {
  const kept = (window.history.state as { calendar?: { month?: string; day?: string } } | null)?.calendar;
  return { month: kept?.month ?? monthOf(today), day: kept?.day ?? today };
}

export function CalendarPage({ tasks: source, onOpenTask }: { tasks: TaskSource; onOpenTask: (id: string) => void }) {
  const today = todayInVietnam();
  const phone = useIsPhone();
  const [view, setView] = useState(() => remembered(today));
  const weeks = weeksOf(view.month);
  const from = weeks[0][0];
  const to = weeks[weeks.length - 1][6];
  // The answer says which range it is for: until the one looked at has arrived, a day is not known to be empty.
  const month = useResource(useCallback(async () => ({ from, events: await listEvents(from, to) }), [from, to]));
  const now = useResource(useCallback(() => listEvents(today, today), [today]));
  const tasks = useResource(source.list);
  const [open, setOpen] = useState<Open | null>(null);
  const [saved, setSaved] = useState<Saved | null>(null);
  const [gone, setGone] = useState(false);
  const opener = useRef<HTMLElement | null>(null);

  useEffect(() => {
    window.history.replaceState({ ...window.history.state, calendar: view }, "");
  }, [view]);

  // A dialog that replaced another cannot know what was pressed first, so the page remembers it.
  useEffect(() => {
    if (!open && opener.current?.isConnected) opener.current.focus();
    if (!open) opener.current = null;
  }, [open]);

  function show(next: Open) {
    opener.current ??= document.activeElement as HTMLElement | null;
    setOpen(next);
  }
  const close = () => setOpen(null);

  const arrived = month.data?.from === from;
  const complete = arrived && !!tasks.data;
  const failed = month.loadError || tasks.loadError;
  const nothing = complete ? "Chưa có việc nào." : failed ? "Chưa tải được đủ việc." : "Đang tải…";
  const days = byDay(month.data?.events ?? [], tasks.data ?? []);
  const press = tasks.data && pressing(tasks.data, today);

  function openItem(item: Item) {
    if (item.kind === "task") onOpenTask(item.task.id);
    else show({ kind: "event", event: item.event });
  }

  function pickDay(date: string) {
    if (phone) setView((v) => ({ ...v, day: date }));
    else show({ kind: "day", date });
  }

  function turn(next: string) {
    setSaved(null);
    setGone(false);
    setView({ month: next, day: next === monthOf(today) ? today : `${next}-01` });
  }

  const reloadEvents = () => Promise.all([month.reload(), now.reload()]);

  /** Shows the grid again and says what the person should know about what they just saved. */
  async function afterSave(event: CalendarEvent, replanned = true) {
    // A series always has a coming time, so only a one-off can be too late to be reminded of.
    const once = event.repeat === "none";
    setGone(false);
    await reloadEvents();
    setSaved({ event, noReminder: replanned && once && Date.parse(event.startsAt) - event.lead * 60_000 < Date.now() });
  }

  async function afterGone() {
    close();
    setSaved(null);
    setGone(true);
    await reloadEvents();
  }

  async function afterDelete() {
    close();
    setSaved(null);
    setGone(false);
    await reloadEvents();
  }

  async function saveEdit(before: CalendarEvent, input: EventInput) {
    let updated: CalendarEvent;
    try {
      updated = await updateEvent(before.id, input);
    } catch (e) {
      if (!isGone(e)) throw e;
      await afterGone();
      return;
    }
    // Changing only words leaves the reminders as they were, so nothing to warn about.
    const replanned =
      input.date !== before.startDate || input.time !== before.time || input.lead !== String(before.lead) || input.repeat !== before.repeat;
    close();
    await afterSave(updated, replanned);
  }

  // A series that began before the grid ends still shows in it.
  const unlisted = !!saved && (saved.event.date > to || (saved.event.repeat === "none" && saved.event.date < from));

  const dayItems = (date: string) => (
    <>
      <ItemList label={`Việc ngày ${dayLabel(date)}`} items={days.get(date) ?? []} empty={nothing} onOpen={openItem} />
      <div className="day-add">
        <Button onClick={() => show({ kind: "newEvent", date })}>Thêm sự kiện</Button>
        <Button onClick={() => show({ kind: "newTask", date })}>Thêm task</Button>
      </div>
    </>
  );

  return (
    <section className="calendar" aria-busy={!failed && !complete}>
      <PageHeader title="Lịch" action={{ label: "Thêm sự kiện", onClick: () => show({ kind: "newEvent" }) }} />

      {/* A count that could not be loaded is left out rather than shown as nothing to do. */}
      <div className="today-sum" role="group" aria-label="Hôm nay">
        <span className="muted">Hôm nay:</span>
        {now.data && <span>{now.data.length} sự kiện</span>}
        {press &&
          (["today", "overdue"] as const).map((which) => {
            const text = `${press[which].length} task ${which === "today" ? "đến hạn" : "quá hạn"}`;
            return press[which].length ? (
              <Button key={which} variant="ghost" onClick={() => show({ kind: "tasks", which })}>
                {text}
              </Button>
            ) : (
              <span key={which}>{text}</span>
            );
          })}
      </div>

      {saved && <SavedNotice saved={saved} unlisted={unlisted} />}
      {gone && (
        <p role="status" className="muted">
          Sự kiện này không còn nữa. Lịch đã được nạp lại.
        </p>
      )}
      {(month.loadError || now.loadError) && <ErrorBanner onRetry={() => void reloadEvents()}>Không tải được sự kiện, hãy thử lại.</ErrorBanner>}
      {tasks.loadError && <ErrorBanner onRetry={() => void tasks.reload()}>Không tải được task, hãy thử lại.</ErrorBanner>}

      <div
        className="month-bar"
        onKeyDown={(k) => {
          if (k.key === "ArrowLeft") turn(addMonths(view.month, -1));
          if (k.key === "ArrowRight") turn(addMonths(view.month, 1));
        }}
      >
        <Button onClick={() => turn(monthOf(today))}>Hôm nay</Button>
        <Button variant="ghost" aria-label="Tháng trước" onClick={() => turn(addMonths(view.month, -1))}>
          ‹
        </Button>
        <Button variant="ghost" aria-label="Tháng sau" onClick={() => turn(addMonths(view.month, 1))}>
          ›
        </Button>
        <h2 aria-live="polite">{monthLabel(view.month)}</h2>
      </div>

      {month.loading && tasks.loading ? (
        <Skeleton />
      ) : (
        <>
          <Card className="month-card">
            <MonthGrid month={view.month} today={today} days={days} phone={phone} selected={view.day} onDay={pickDay} onOpen={openItem} />
          </Card>
          {phone && (
            <Card className="day-panel">
              <h3>{dayLabel(view.day)}</h3>
              {dayItems(view.day)}
            </Card>
          )}
        </>
      )}

      {open?.kind === "day" && (
        <Dialog key="day" title={dayLabel(open.date)} onClose={close}>
          {dayItems(open.date)}
          <div className="dialog-close">
            <Button variant="ghost" onClick={close}>
              Đóng
            </Button>
          </div>
        </Dialog>
      )}

      {open?.kind === "tasks" && press && (
        <Dialog key="tasks" title={TASK_LISTS[open.which]} onClose={close}>
          <ItemList
            label={TASK_LISTS[open.which]}
            items={press[open.which].map((task): Item => ({ kind: "task", key: task.id, date: task.date!, task }))}
            empty="Không còn task nào."
            withDay
            onOpen={openItem}
          />
          <div className="dialog-close">
            <Button variant="ghost" onClick={close}>
              Đóng
            </Button>
          </div>
        </Dialog>
      )}

      {open?.kind === "newEvent" && (
        <Dialog key="newEvent" title="Thêm sự kiện" onClose={close}>
          <EventForm
            label="Thêm sự kiện"
            submitLabel="Lưu sự kiện"
            date={open.date}
            onCancel={close}
            onSubmit={async (input) => {
              const created = await createEvent(input);
              close();
              await afterSave(created);
            }}
          />
        </Dialog>
      )}

      {open?.kind === "newTask" && (
        <Dialog key="newTask" title="Thêm task" onClose={close}>
          <NewTaskForm
            date={open.date}
            onCancel={close}
            onSubmit={async (title) => {
              await source.create(title, open.date);
              close();
              await tasks.reload();
            }}
          />
        </Dialog>
      )}

      {open?.kind === "event" && (
        <Dialog key="event" title="Sự kiện" onClose={close}>
          <p className="muted">{dayLabel(open.event.date)}</p>
          <ul className="events" aria-label="Chi tiết sự kiện">
            <EventRow event={open.event} onEdit={() => show({ kind: "editEvent", event: open.event })} onDeleted={afterDelete} onGone={afterGone} />
          </ul>
          <div className="dialog-close">
            <Button variant="ghost" onClick={close}>
              Đóng
            </Button>
          </div>
        </Dialog>
      )}

      {open?.kind === "editEvent" && (
        <Dialog key="editEvent" title="Sửa sự kiện" onClose={close}>
          <EventForm label="Sửa sự kiện" submitLabel="Lưu thay đổi" initial={open.event} onCancel={close} onSubmit={(input) => saveEdit(open.event, input)} />
        </Dialog>
      )}
    </section>
  );
}
