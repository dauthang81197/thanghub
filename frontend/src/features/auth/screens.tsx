import { Button, Card, ErrorBanner, Logo } from "../../shared/ui";
import { GOOGLE_LOGIN_URL } from "./api";
import "./auth.css";

export function LoadingScreen() {
  return (
    <main className="center" aria-busy="true">
      <p className="muted">Đang tải…</p>
    </main>
  );
}

export function UnreachableScreen({ onRetry }: { onRetry: () => void }) {
  return (
    <main className="center">
      <Card className="login">
        <Logo />
        <ErrorBanner>Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.</ErrorBanner>
        <Button variant="primary" onClick={onRetry}>
          Thử lại
        </Button>
      </Card>
    </main>
  );
}

export function SignInScreen({ expired }: { expired?: boolean }) {
  const failed = new URLSearchParams(window.location.search).has("error");
  return (
    <main className="center">
      <Card className="login">
        <Logo />
        <h1>Đăng nhập</h1>
        {expired && <ErrorBanner>Phiên đã hết hạn, hãy đăng nhập lại.</ErrorBanner>}
        {failed && <ErrorBanner>Đăng nhập không thành công, hãy thử lại.</ErrorBanner>}
        <Button variant="primary" href={GOOGLE_LOGIN_URL}>
          Đăng nhập bằng Google
        </Button>
      </Card>
    </main>
  );
}
