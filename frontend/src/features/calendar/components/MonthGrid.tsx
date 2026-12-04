import { type Item, monthLabel, monthOf, spokenDay, WEEKDAYS, weeksOf } from "../month";
import { ItemButton } from "./ItemButton";

/** As many items as a desktop cell shows before it only counts the rest. */
const SHOWN = 3;

/**
 * Six weeks at most, Monday first. On a desktop a day lists its items and is opened by its number or its
 * empty room; on a phone a day only counts them and pressing it selects it.
 */
export function MonthGrid({
  month,
  today,
  days,
  phone,
  selected,
  onDay,
  onOpen,
}: {
  month: string;
  today: string;
  days: Map<string, Item[]>;
  phone: boolean;
  selected: string;
  onDay: (date: string) => void;
  onOpen: (item: Item) => void;
}) {
  return (
    <table className={phone ? "month month-phone" : "month"} aria-label={`Lưới ${monthLabel(month).toLowerCase()}`}>
      <thead>
        <tr>
          {WEEKDAYS.map(([short, long]) => (
            <th key={short} scope="col" abbr={long}>
              {short}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {weeksOf(month).map((week) => (
          <tr key={week[0]}>
            {week.map((date) => {
              const items = days.get(date) ?? [];
              const classes = [monthOf(date) !== month && "other", date === today && "today", phone && date === selected && "selected"];
              const number = Number(date.slice(8));
              return (
                <td key={date} data-date={date} className={classes.filter(Boolean).join(" ")} onClick={phone ? undefined : () => onDay(date)}>
                  {phone ? (
                    <button
                      type="button"
                      className="day-pick"
                      aria-label={spokenDay(date, items.length)}
                      aria-pressed={date === selected}
                      aria-current={date === today ? "date" : undefined}
                      onClick={() => onDay(date)}
                    >
                      <span className="day-number">{number}</span>
                      {items.length > 0 && <span className="day-count">{items.length}</span>}
                    </button>
                  ) : (
                    <>
                      <button
                        type="button"
                        className="day-number"
                        aria-label={spokenDay(date, items.length)}
                        aria-current={date === today ? "date" : undefined}
                        onClick={(e) => {
                          e.stopPropagation();
                          onDay(date);
                        }}
                      >
                        {number}
                      </button>
                      {items.slice(0, SHOWN).map((item) => (
                        <ItemButton key={item.key} item={item} onOpen={onOpen} />
                      ))}
                      {items.length > SHOWN && (
                        <button
                          type="button"
                          className="day-more"
                          onClick={(e) => {
                            e.stopPropagation();
                            onDay(date);
                          }}
                        >
                          +{items.length - SHOWN} việc nữa
                        </button>
                      )}
                    </>
                  )}
                </td>
              );
            })}
          </tr>
        ))}
      </tbody>
    </table>
  );
}
