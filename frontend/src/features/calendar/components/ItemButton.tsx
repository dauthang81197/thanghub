import { type Item, spokenOf, titleOf } from "../month";

/** One event or task, as pressed in a day of the grid or in a list. */
export function ItemButton({ item, onOpen, withDay }: { item: Item; onOpen: (item: Item) => void; withDay?: boolean }) {
  const done = item.kind === "task" && item.task.done;
  const time = item.kind === "event" ? item.event.time : item.task.time;
  const day = withDay ? item.date.split("-").reverse().join("/") : "";
  return (
    <button
      type="button"
      className={`cal-item cal-${item.kind}${done ? " cal-done" : ""}`}
      aria-label={day ? `${spokenOf(item)}, ${day}` : spokenOf(item)}
      title={titleOf(item)}
      onClick={(e) => {
        e.stopPropagation(); // not also a press on the day around it
        onOpen(item);
      }}
    >
      {item.kind === "task" && <span aria-hidden="true">{done ? "☑" : "☐"}</span>}
      {(day || time) && <span className="cal-time">{[day, time].filter(Boolean).join(" ")}</span>}
      <span className="cal-name">{titleOf(item)}</span>
    </button>
  );
}
