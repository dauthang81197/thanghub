import { useEffect, useRef } from "react";
import { dayLabel } from "../labels";
import { hourOf, type Item, weekdayOf } from "../month";
import { ItemButton } from "./ItemButton";

const HOURS = Array.from({ length: 24 }, (_, h) => h);
/** The hour in view when the grid opens, unless something happens earlier. */
const MORNING = 7;
/** How many items without a time fit before their cell scrolls. */
const FEW = 3;
const clock = (hour: number) => `${String(hour).padStart(2, "0")}:00`;

/**
 * One or seven days as columns of hours, with a row above for what has no time. Items of an hour are stacked
 * and the row grows with them, so none ever covers another.
 */
export function TimeGrid({
  label,
  dates,
  today,
  days,
  complete,
  onSlot,
  onOpen,
}: {
  label: string;
  dates: string[];
  today: string;
  days: Map<string, Item[]>;
  /** Whether everything these days hold has arrived. */
  complete: boolean;
  onSlot: (date: string, time?: string) => void;
  onOpen: (item: Item) => void;
}) {
  const scroller = useRef<HTMLDivElement>(null);
  const early = dates.flatMap((d) => (days.get(d) ?? []).map(hourOf)).filter((h): h is number => h !== null);
  const first = Math.min(MORNING, ...early);

  // The opening hour follows what arrives until these days are all in; after that, loading again must not
  // pull the person away.
  const shown = dates.join();
  const settled = useRef("");
  useEffect(() => {
    const box = scroller.current;
    const row = box?.querySelector<HTMLElement>(`tr[data-hour="${first}"]`);
    if (settled.current === shown || !box || !row) return;
    box.scrollTop = row.offsetTop - (box.querySelector("thead")?.offsetHeight ?? 0);
    if (complete) settled.current = shown;
  }, [shown, complete, first]);

  const cell = (date: string, hour: number | null) => {
    const items = (days.get(date) ?? []).filter((item) => hourOf(item) === hour);
    return (
      <td key={date} data-date={date} className={date === today ? "today" : undefined} onClick={() => onSlot(date, hour === null ? undefined : clock(hour))}>
        <div className="slot">
          {items.length > 0 && (
            <div className="slot-items">
              {items.map((item) => (
                <ItemButton key={item.key} item={item} onOpen={onOpen} />
              ))}
            </div>
          )}
          {/* The row without a time scrolls inside itself past a few items, so it says how many there are. */}
          {hour === null && items.length > FEW && <span className="slot-count">{items.length} việc</span>}
          <button type="button" className="slot-add" aria-label={`Tạo ${hour === null ? "việc cả ngày" : `lúc ${clock(hour)}`}, ${dayLabel(date)}`} />
        </div>
      </td>
    );
  };

  return (
    <div className="time-scroll" ref={scroller}>
      <table className="time-grid" aria-label={label}>
        <thead>
          <tr>
            <td className="hour" />
            {dates.map((date) => (
              <th key={date} scope="col" aria-label={dayLabel(date)} aria-current={date === today ? "date" : undefined} className={date === today ? "today" : undefined}>
                {weekdayOf(date)} <span className="day-number">{Number(date.slice(8))}</span>
              </th>
            ))}
          </tr>
          <tr className="all-day">
            <th scope="row" className="hour">
              Cả ngày
            </th>
            {dates.map((date) => cell(date, null))}
          </tr>
        </thead>
        <tbody>
          {HOURS.map((hour) => (
            <tr key={hour} data-hour={hour}>
              <th scope="row" className="hour">
                {clock(hour)}
              </th>
              {dates.map((date) => cell(date, hour))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
