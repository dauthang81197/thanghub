import type { Item } from "../month";
import { ItemButton } from "./ItemButton";

export function ItemList({ label, items, empty, withDay, onOpen }: { label: string; items: Item[]; empty: string; withDay?: boolean; onOpen: (item: Item) => void }) {
  if (items.length === 0) return <p className="muted">{empty}</p>;
  return (
    <ul className="cal-list" aria-label={label}>
      {items.map((item) => (
        <li key={item.key}>
          <ItemButton item={item} withDay={withDay} onOpen={onOpen} />
        </li>
      ))}
    </ul>
  );
}
