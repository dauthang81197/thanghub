import type { ReactNode } from "react";
import type { Me } from "../../features/auth";
import { Button, Logo } from "../../shared/ui";
import { COMING_SOON, SIDEBAR_ITEMS, TABBAR_ITEMS } from "../navigation";
import type { Section } from "../routing";
import { NavLink } from "./NavLink";
import "./layout.css";

/** Sidebar on wide screens, bottom bar on phones, the page in between. */
export function AppLayout({
  me,
  section,
  alertCount,
  onNavigate,
  onSignOut,
  topbar,
  children,
}: {
  me: Me;
  section: Section;
  alertCount: number;
  onNavigate: (section: Section) => void;
  onSignOut: () => void;
  topbar?: ReactNode;
  children: ReactNode;
}) {
  const link = { section, alertCount, onNavigate };
  return (
    <div className="app">
      <aside className="sidebar">
        <Logo />
        <nav className="nav" aria-label="Điều hướng chính">
          {SIDEBAR_ITEMS.map((i) => (
            <NavLink key={i.section} item={i} {...link} />
          ))}
          {COMING_SOON.map((name) => (
            <span key={name} className="soon" aria-disabled="true">
              {name} <span className="tag">Sắp có</span>
            </span>
          ))}
        </nav>
        <div className="grow" />
        <div className="account">
          <strong>Xin chào, {me.name || me.email}</strong>
          <span>{me.email}</span>
          <Button variant="ghost" onClick={onSignOut}>
            Đăng xuất
          </Button>
        </div>
      </aside>

      <main className="main">
        <div className="topbar">{topbar}</div>
        {children}
      </main>

      <nav className="tabbar" aria-label="Điều hướng">
        {TABBAR_ITEMS.map((i) => (
          <NavLink key={i.section} item={i} {...link} />
        ))}
      </nav>
    </div>
  );
}
