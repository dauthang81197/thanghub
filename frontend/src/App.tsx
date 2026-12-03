import { useEffect, useState } from "react";
import BooksPage from "./BooksPage";
import CalendarPage from "./CalendarPage";
import Documentation from "./Documentation";
import ExpensePage, { type ExpenseTab } from "./ExpensePage";
import ReminderBell from "./ReminderBell";
import { GOOGLE_LOGIN_URL, loadSession, logout, onSessionExpired, type Me } from "./api";

type View = { kind: "loading" } | { kind: "unreachable" } | { kind: "signed-out"; expired?: boolean } | { kind: "signed-in"; me: Me };
type Section = ExpenseTab | "account" | "documentation" | "books" | "calendar";

const DOCS_PATH = "/documentation";
const BOOKS_PATH = "/books";
const CALENDAR_PATH = "/calendar";
const PATHS: Partial<Record<Section, string>> = { documentation: DOCS_PATH, books: BOOKS_PATH, calendar: CALENDAR_PATH };
const sectionOfPath = (path: string): Section =>
  (Object.keys(PATHS) as Section[]).find((s) => PATHS[s] === path) ?? "overview";

export default function App() {
  const [view, setView] = useState<View>({ kind: "loading" });
  const [logoutFailed, setLogoutFailed] = useState(false);
  // Budget alerts not hidden yet; the app keeps the count so the nav can show a dot.
  const [alertCount, setAlertCount] = useState(0);
  const [section, setSectionState] = useState<Section>(() => sectionOfPath(window.location.pathname));

  // Tiny router: /documentation is its own page, everything else is the app; Back/Forward work.
  function setSection(next: Section) {
    const path = PATHS[next] ?? "/";
    if (window.location.pathname !== path) window.history.pushState({}, "", path);
    setSectionState(next);
  }
  useEffect(() => {
    const onPop = () => setSectionState(sectionOfPath(window.location.pathname));
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  // Bumped by "Thử lại" to ask for the session again.
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let alive = true;
    setView({ kind: "loading" });
    loadSession()
      .then((s) => alive && setView(s.state === "signed-in" ? { kind: "signed-in", me: s.me } : { kind: "signed-out" }))
      .catch(() => alive && setView({ kind: "unreachable" }));
    return () => {
      alive = false;
    };
  }, [attempt]);

  const signedIn = view.kind === "signed-in";
  useEffect(() => {
    if (!signedIn) return;
    return onSessionExpired(() => setView({ kind: "signed-out", expired: true }));
  }, [signedIn]);

  if (view.kind === "loading") {
    return (
      <main className="center" aria-busy="true">
        <p className="muted">Đang tải…</p>
      </main>
    );
  }

  if (view.kind === "unreachable") {
    return (
      <main className="center">
        <div className="card login">
          <div className="logo">
            <i aria-hidden="true" />
            ThangHub
          </div>
          <p role="alert" className="banner">
            Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.
          </p>
          <button type="button" className="btn primary" onClick={() => setAttempt((n) => n + 1)}>
            Thử lại
          </button>
        </div>
      </main>
    );
  }

  if (view.kind === "signed-out") {
    const failed = new URLSearchParams(window.location.search).has("error");
    return (
      <main className="center">
        <div className="card login">
          <div className="logo">
            <i aria-hidden="true" />
            ThangHub
          </div>
          <h1>Đăng nhập</h1>
          {view.expired && (
            <p role="alert" className="banner">
              Phiên đã hết hạn, hãy đăng nhập lại.
            </p>
          )}
          {failed && (
            <p role="alert" className="banner">
              Đăng nhập không thành công, hãy thử lại.
            </p>
          )}
          <a className="btn primary" href={GOOGLE_LOGIN_URL}>
            Đăng nhập bằng Google
          </a>
        </div>
      </main>
    );
  }

  const me = view.me;
  async function signOut() {
    try {
      await logout();
      setLogoutFailed(false);
      setView({ kind: "signed-out" });
    } catch {
      setLogoutFailed(true);
    }
  }

  const tab: ExpenseTab = section === "categories" || section === "goals" ? section : "overview";

  return (
    <div className="app">
      <aside className="sidebar">
        <div className="logo">
          <i aria-hidden="true" />
          ThangHub
        </div>
        <nav className="nav" aria-label="Điều hướng chính">
          <a
            href="#chi-tieu"
            aria-current={section === "overview" || section === "categories" || section === "goals" ? "page" : undefined}
            onClick={(e) => {
              e.preventDefault();
              setSection("overview");
            }}
          >
            Chi tiêu
            {alertCount > 0 && (
              <>
                <span className="dot" aria-hidden="true" />
                <span className="sr">{alertCount} cảnh báo ngân sách</span>
              </>
            )}
          </a>
          <a
            href={DOCS_PATH}
            aria-current={section === "documentation" ? "page" : undefined}
            onClick={(e) => {
              e.preventDefault();
              setSection("documentation");
            }}
          >
            Tài liệu
          </a>
          <a
            href={BOOKS_PATH}
            aria-current={section === "books" ? "page" : undefined}
            onClick={(e) => {
              e.preventDefault();
              setSection("books");
            }}
          >
            Sách
          </a>
          <a
            href={CALENDAR_PATH}
            aria-current={section === "calendar" ? "page" : undefined}
            onClick={(e) => {
              e.preventDefault();
              setSection("calendar");
            }}
          >
            Lịch
          </a>
          {["Task"].map((name) => (
            <span key={name} className="soon" aria-disabled="true">
              {name} <span className="tag">Sắp có</span>
            </span>
          ))}
        </nav>
        <div className="grow" />
        <div className="account">
          <strong>Xin chào, {me.name || me.email}</strong>
          <span>{me.email}</span>
          <button type="button" className="btn ghost" onClick={signOut}>
            Đăng xuất
          </button>
        </div>
      </aside>

      <main className="main">
        {logoutFailed && (
          <p role="alert" className="banner">
            Đăng xuất không thành công, hãy thử lại.
          </p>
        )}
        <div className="topbar">
          <ReminderBell />
        </div>
        {section === "documentation" ? (
          <Documentation />
        ) : section === "books" ? (
          <BooksPage />
        ) : section === "calendar" ? (
          <CalendarPage />
        ) : section === "account" ? (
          <section>
            <h1>Tài khoản</h1>
            <div className="card">
              <p>{me.name || me.email}</p>
              <p className="muted">{me.email}</p>
              <a
                className="btn"
                href={DOCS_PATH}
                onClick={(e) => {
                  e.preventDefault();
                  setSection("documentation");
                }}
              >
                Tài liệu
              </a>
              <button type="button" className="btn" onClick={signOut}>
                Đăng xuất
              </button>
            </div>
          </section>
        ) : (
          <ExpensePage tab={tab} onTab={setSection} onAlerts={setAlertCount} />
        )}
      </main>

      <nav className="tabbar" aria-label="Điều hướng">
        <a
          href="#chi-tieu"
          aria-current={section === "overview" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("overview");
          }}
        >
          Chi tiêu
          {alertCount > 0 && (
            <>
              <span className="dot" aria-hidden="true" />
              <span className="sr">{alertCount} cảnh báo ngân sách</span>
            </>
            )}
        </a>
        <a
          href="#danh-muc"
          aria-current={section === "categories" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("categories");
          }}
        >
          Danh mục
        </a>
        <a
          href="#muc-tieu"
          aria-current={section === "goals" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("goals");
          }}
        >
          Mục tiêu
        </a>
        <a
          href={BOOKS_PATH}
          aria-current={section === "books" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("books");
          }}
        >
          Sách
        </a>
        <a
          href={CALENDAR_PATH}
          aria-current={section === "calendar" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("calendar");
          }}
        >
          Lịch
        </a>
        <a
          href="#tai-khoan"
          aria-current={section === "account" ? "page" : undefined}
          onClick={(e) => {
            e.preventDefault();
            setSection("account");
          }}
        >
          Tài khoản
        </a>
      </nav>
    </div>
  );
}
