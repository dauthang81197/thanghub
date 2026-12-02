import { useEffect, useState } from "react";
import ExpensePage from "./ExpensePage";
import { GOOGLE_LOGIN_URL, loadSession, logout, type Me } from "./api";

type View = { kind: "loading" } | { kind: "signed-out" } | { kind: "signed-in"; me: Me };

export default function App() {
  const [view, setView] = useState<View>({ kind: "loading" });
  const [logoutFailed, setLogoutFailed] = useState(false);

  useEffect(() => {
    let alive = true;
    loadSession()
      .then((s) => alive && setView(s.state === "signed-in" ? { kind: "signed-in", me: s.me } : { kind: "signed-out" }))
      .catch(() => alive && setView({ kind: "signed-out" }));
    return () => {
      alive = false;
    };
  }, []);

  if (view.kind === "loading") return <main><p>Đang tải…</p></main>;

  if (view.kind === "signed-out") {
    const failed = new URLSearchParams(window.location.search).has("error");
    return (
      <main>
        <h1>ThangHub</h1>
        {failed && <p role="alert">Đăng nhập không thành công, hãy thử lại.</p>}
        <a href={GOOGLE_LOGIN_URL}>Đăng nhập bằng Google</a>
      </main>
    );
  }

  return (
    <main>
      <h1>ThangHub</h1>
      <p>Xin chào, {view.me.name || view.me.email}</p>
      <p>{view.me.email}</p>
      <button
        onClick={async () => {
          try {
            await logout();
            setLogoutFailed(false);
            setView({ kind: "signed-out" });
          } catch {
            setLogoutFailed(true);
          }
        }}
      >
        Đăng xuất
      </button>
      <ExpensePage />
      {logoutFailed && <p role="alert">Đăng xuất không thành công, hãy thử lại.</p>}
    </main>
  );
}
