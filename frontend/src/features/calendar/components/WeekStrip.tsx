import { type Item, spokenDay, weekdayOf } from "../month";

/** The week on a phone: seven days to pick from; the hours of the picked one stand below. */
export function WeekStrip({
  dates,
  today,
  selected,
  days,
  onDay,
}: {
  dates: string[];
  today: string;
  selected: string;
  days: Map<string, Item[]>;
  onDay: (date: string) => void;
}) {
  return (
    <div className="week-strip" role="group" aria-label="Các ngày trong tuần">
      {dates.map((date) => {
        const count = days.get(date)?.length ?? 0;
        return (
          <button
            key={date}
            type="button"
            className={`day-pick${date === today ? " today" : ""}`}
            aria-label={spokenDay(date, count)}
            aria-pressed={date === selected}
            aria-current={date === today ? "date" : undefined}
            onClick={() => onDay(date)}
          >
            <span>{weekdayOf(date)}</span>
            <span className="day-number">{Number(date.slice(8))}</span>
            <span className="day-count">{count || " "}</span>
          </button>
        );
      })}
    </div>
  );
}
