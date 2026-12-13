import { useMemo } from "react";
import { EventCalendar, type SchedulerEvent } from "../../../shared/ui/EventCalendar";
import type { Item } from "../month";
import { asDate, toScheduler, vietnam, ZONE } from "../schedule";
import { MODES, type View } from "../view";

/**
 * MUI's event calendar over this app's events and tasks. It only draws and drags: opening, making and
 * saving stay with the page, which has the forms and knows the server.
 */
export default function Schedule({
  view,
  items,
  onView,
  onSlot,
  onOpen,
  onMove,
}: {
  view: View;
  items: Item[];
  onView: (view: View) => void;
  onSlot: (date: string, time?: string) => void;
  onOpen: (item: Item) => void;
  onMove: (item: Item, date: string, time: string | null) => void;
}) {
  const events = useMemo(() => items.map(toScheduler), [items]);
  const byKey = useMemo(() => new Map(items.map((item) => [item.key, item])), [items]);
  const visibleDate = useMemo(() => asDate(view.day), [view.day]);

  /** A drop comes back as the whole list with one model replaced. */
  function changed(next: SchedulerEvent[]) {
    const before = new Set(events);
    for (const model of next) {
      const item = byKey.get(String(model.id));
      if (!item || before.has(model)) continue;
      const to = vietnam(model.start);
      onMove(item, to.date, model.allDay ? null : to.time);
    }
  }

  return (
    <div className="schedule">
      <EventCalendar
        events={events}
        onEventsChange={changed}
        view={view.mode}
        views={MODES}
        onViewChange={(mode) => onView({ ...view, mode })}
        visibleDate={visibleDate}
        onVisibleDateChange={(date) => onView({ ...view, day: vietnam(date).date })}
        displayTimezone={ZONE}
        viewConfig={{ week: { initialScrollTime: 7 }, day: { initialScrollTime: 7 } }}
        areEventsResizable={false}
        eventDeletion={false}
        onEventEditingStart={(occurrence, details) => {
          details.cancel();
          const item = byKey.get(String(occurrence.id));
          if (item) return onOpen(item);
          const start = vietnam(new Date(occurrence.start.epochMilliseconds));
          onSlot(start.date, occurrence.allDay || view.mode === "month" ? undefined : start.time);
        }}
      />
    </div>
  );
}
