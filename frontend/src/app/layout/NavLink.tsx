import type { NavItem } from "../navigation";
import type { Section } from "../routing";

export function NavLink({
  item,
  section,
  search = "",
  alertCount,
  onNavigate,
}: {
  item: NavItem;
  section: Section;
  search?: string;
  alertCount: number;
  onNavigate: (s: Section, query?: string) => void;
}) {
  const Icon = item.icon;
  return (
    <a
      href={item.href}
      aria-current={
        item.covers.includes(section) && (!item.query || new URLSearchParams(search).get("project") === new URLSearchParams(item.query).get("project"))
          ? "page"
          : undefined
      }
      data-grouped={item.group ? "" : undefined}
      onClick={(e) => {
        e.preventDefault();
        onNavigate(item.section, item.query);
      }}
    >
      <Icon />
      <span className="nav-label">{item.label}</span>
      {item.showsAlerts && alertCount > 0 && (
        <>
          <span className="dot" aria-hidden="true" />
          <span className="sr">{alertCount} cảnh báo ngân sách</span>
        </>
      )}
    </a>
  );
}
