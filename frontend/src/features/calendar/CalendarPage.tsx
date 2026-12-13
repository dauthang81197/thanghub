import { lazy, Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { isGone } from "../../shared/api";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, Card, Dialog, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { type CalendarEvent, createEvent, type EventInput, listEvents, updateEvent } from "./api";
import { EventForm } from "./components/EventForm";
import { EventRow } from "./components/EventRow";
import { GooglePanel } from "./components/GooglePanel";
import { ItemList } from "./components/ItemList";
import { NewTaskForm } from "./components/NewTaskForm";
import { SavedNotice, type Saved } from "./components/SavedNotice";
import { dayLabel, todayInVietnam } from "./labels";
import { byDay, type Item, pressing } from "./month";
import { datesOf } from "./schedule";
import type { TaskSource } from "./tasks";
import { chooseMode, remembered, type View } from "./view";
import "./calendar.css";

// The calendar grid is the largest part of the app, so it is fetched only when this page is opened.
const Schedule = lazy(() => import("./components/Schedule"));

/** The one dialog that can be open. */
type Open =
  | { kind: "slot"; date: string; time?: string }
  | { kind: "newEvent"; date?: string; time?: string }
  | { kind: "newTask"; date: string; time?: string }
  | { kind: "event"; event: CalendarEvent }
  | { kind: "editEvent"; event: CalendarEvent }
  | { kind: "tasks"; which: "today" | "overdue" };

const TASK_LISTS = { today: "Task đến hạn hôm nay", overdue: "Task quá hạn" };

export function CalendarPage({
  tasks: source,
  onOpenTask,
  dataVersion = 0,
}: {
  tasks: TaskSource;
  onOpenTask: (id: string) => void;
  /** Goes up when data was changed from outside the page. */
  dataVersion?: number;
}) {
  const today = todayInVietnam();
  const [view, setView] = useState(() => remembered(today));
  const dates = datesOf(view);
  const from = dates[0];
  const to = dates[dates.length - 1];
  // The answer says which range it is for: until the one looked at has arrived, a day is not known to be empty.
  const range = useResource(useCallback(async () => ({ from, to, events: await listEvents(from, to) }), [from, to]));
  const now = useResource(useCallback(() => listEvents(today, today), [today]));
  const tasks = useResource(source.list);
  const [open, setOpen] = useState<Open | null>(null);
  const [saved, setSaved] = useState<Saved | null>(null);
  const [gone, setGone] = useState(false);
  const [moveFailed, setMoveFailed] = useState(false);
  /** A drop being saved, shown where it landed until the server's answer is in. */
  const [moving, setMoving] = useState<Item | null>(null);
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

  const arrived = range.data?.from === from && range.data.to === to;
  const complete = arrived && !!tasks.data;
  const failed = range.loadError || tasks.loadError;
  const nothing = complete ? "Chưa có việc nào." : failed ? "Chưa tải được đủ việc." : "Đang tải…";
  // Kept the same between renders, so the grid does not rebuild what has not changed.
  const days = useMemo(() => byDay(range.data?.events ?? [], tasks.data ?? []), [range.data, tasks.data]);
  const items = useMemo(() => [...days.values()].flat().map((item) => (item.key === moving?.key ? moving : item)), [days, moving]);
  const press = tasks.data && pressing(tasks.data, today);

  function openItem(item: Item) {
    if (item.kind === "task") onOpenTask(item.task.id);
    else show({ kind: "event", event: item.event });
  }

  /** Looks somewhere else; what was said about the last save no longer applies there. */
  function look(next: View) {
    if (next.mode !== view.mode) chooseMode(next.mode);
    setSaved(null);
    setGone(false);
    setMoveFailed(false);
    setView(next);
  }

  const reloadEvents = () => Promise.all([range.reload(), now.reload()]);
  useOnBump(dataVersion, () => {
    // What was said about the last save may no longer be true. The view and day looked at stay.
    setSaved(null);
    setGone(false);
    void reloadEvents();
    void tasks.reload();
  });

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

  /** A drop: shown where it landed at once, then saved; a refusal puts it back and says so. */
  async function move(item: Item, date: string, time: string | null) {
    setMoveFailed(false);
    setSaved(null);
    try {
      if (item.kind === "event") {
        // An event always has a time, so a drop on a whole day keeps the one it had.
        const { event } = item;
        const to = { ...event, date, startDate: date, time: view.mode === "month" || !time ? event.time : time };
        if (to.date === event.date && to.time === event.time) return;
        setMoving({ ...item, date, event: to });
        await saveMoved(event, { title: event.title, date: to.date, time: to.time, note: event.note ?? "", lead: String(event.lead), repeat: event.repeat });
      } else {
        const { task } = item;
        const to = { ...task, date, time: view.mode === "month" ? task.time : time };
        if (to.date === task.date && to.time === task.time) return;
        setMoving({ ...item, date, task: to });
        await source.move(to);
        await tasks.reload();
      }
    } catch {
      setMoveFailed(true);
    } finally {
      setMoving(null);
    }
  }

  async function saveMoved(before: CalendarEvent, input: EventInput) {
    let updated: CalendarEvent;
    try {
      updated = await updateEvent(before.id, input);
    } catch (e) {
      if (!isGone(e)) throw e;
      await afterGone();
      return;
    }
    await afterSave(updated);
  }

  // Asked of what arrived for these days, since whether a series reaches them depends on how it repeats.
  const unlisted = !!saved && arrived && !range.data!.events.some((e) => e.id === saved.event.id);

  return (
    <section className="calendar" aria-busy={!failed && !complete}>
      <PageHeader title="Lịch" action={{ label: "Thêm sự kiện", onClick: () => show({ kind: "newEvent" }) }} />

      <GooglePanel />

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
      {(range.loadError || now.loadError) && <ErrorBanner onRetry={() => void reloadEvents()}>Không tải được sự kiện, hãy thử lại.</ErrorBanner>}
      {tasks.loadError && <ErrorBanner onRetry={() => void tasks.reload()}>Không tải được task, hãy thử lại.</ErrorBanner>}

      {moveFailed && <ErrorBanner>Không dời được, lịch đã trở về như cũ.</ErrorBanner>}
      {/* Empty hours must not read as free time while their days are not all in. */}
      {!complete && !(range.loading && tasks.loading) && (
        <p role="status" className="muted">
          {nothing}
        </p>
      )}

      {range.loading && tasks.loading ? (
        <Skeleton />
      ) : (
        <Suspense fallback={<Skeleton />}>
          <Card className="month-card">
            <Schedule
              view={view}
              items={items}
              onView={look}
              onSlot={(date, time) => show({ kind: "slot", date, time })}
              onOpen={openItem}
              onMove={(item, date, time) => void move(item, date, time)}
            />
          </Card>
        </Suspense>
      )}

      {open?.kind === "slot" && (
        <Dialog key="slot" title={`${dayLabel(open.date)}, ${open.time ?? "cả ngày"}`} onClose={close}>
          {!open.time && <ItemList label={`Việc ngày ${dayLabel(open.date)}`} items={days.get(open.date) ?? []} empty={nothing} onOpen={openItem} />}
          <div className="day-add">
            <Button onClick={() => show({ kind: "newEvent", date: open.date, time: open.time })}>Thêm sự kiện</Button>
            <Button onClick={() => show({ kind: "newTask", date: open.date, time: open.time })}>Thêm task</Button>
          </div>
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
            time={open.time}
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
            time={open.time}
            onCancel={close}
            onSubmit={async (title) => {
              await source.create(title, open.date, open.time);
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
