import { Fragment, type ReactNode } from "react";
import type { Me } from "../../features/auth";
import { Logo, SignOutIcon } from "../../shared/ui";
import { SIDEBAR_ITEMS, TABBAR_ITEMS } from "../navigation";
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
          {SIDEBAR_ITEMS.map((i, n) => (
            <Fragment key={i.section}>
              {i.group && SIDEBAR_ITEMS[n - 1]?.group !== i.group && <span className="nav-group">{i.group}</span>}
              <NavLink item={i} {...link} />
            </Fragment>
          ))}
        </nav>
        <div className="grow" />
        <div className="account">
          <div className="account-who">
            <span className="avatar" aria-hidden="true">
              {Array.from(me.name || me.email)[0]?.toUpperCase()}
            </span>
            <div>
              <strong title={me.name || me.email}>Xin chào, {me.name || me.email}</strong>
              <span title={me.email}>{me.email}</span>
            </div>
          </div>
          <button type="button" className="sign-out" onClick={onSignOut}>
            <SignOutIcon />
            Đăng xuất
          </button>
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
