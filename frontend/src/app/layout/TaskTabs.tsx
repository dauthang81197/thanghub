import { NavTabs } from "../../shared/ui";
import type { Section } from "../routing";

/** Today's work beside every task; on a phone this is how one reaches the other. */
export function TaskTabs({ section, onNavigate }: { section: "today" | "tasks"; onNavigate: (section: Section) => void }) {
  return (
    <NavTabs
      label="Task"
      value={section}
      onChange={onNavigate}
      options={[
        { value: "today", label: "Hôm nay" },
        { value: "tasks", label: "Tất cả task" },
      ]}
    />
  );
}
