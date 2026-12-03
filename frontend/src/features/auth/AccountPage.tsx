import type { ReactNode } from "react";
import { Button, Card, PageHeader } from "../../shared/ui";
import type { Me } from "./api";
import "./auth.css";

export function AccountPage({ me, onSignOut, links }: { me: Me; onSignOut: () => void; links?: ReactNode }) {
  return (
    <section>
      <PageHeader title="Tài khoản" />
      <Card>
        <p>{me.name || me.email}</p>
        <p className="muted">{me.email}</p>
        <div className="account-actions">
          {links}
          <Button onClick={onSignOut}>Đăng xuất</Button>
        </div>
      </Card>
    </section>
  );
}
