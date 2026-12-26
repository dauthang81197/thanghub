import { useState } from "react";
import { Button, EmptyState, PageHeader } from "../../shared/ui";
import { type Account, accounts } from "./api";
import { type ProjectData, useEditing } from "./data";
import { EntityDialog } from "./EntityDialog";
import { Row } from "./Row";

/** Logins noted for the project. A password stays covered until asked for. */
export function AccountTab({ data, onOpenTask }: { data: ProjectData; onOpenTask: (id: string) => void }) {
  const { editing, edit, close, saved } = useEditing<Account>(data);
  const add = () => edit();

  return (
    <>
      <PageHeader sub title="Tài khoản" action={{ label: "Thêm tài khoản", onClick: add }} />
      {data.accounts.length === 0 ? (
        <EmptyState message="Chưa có tài khoản nào." action={{ label: "Thêm tài khoản", onClick: add }} />
      ) : (
        <ul className="prj-list">
          {data.accounts.map((a) => {
            const tasks = data.tasks.filter((t) => t.account === a.id);
            return (
              <Row
                key={a.id}
                name={a.name}
                question="Xóa tài khoản này? Không khôi phục được."
                onEdit={() => edit(a)}
                onDelete={async () => {
                  await accounts.remove(a.id);
                  await data.reload();
                }}
                onError={data.fail}
              >
                <strong>{a.name}</strong>
                {a.url &&
                  // Only a web address is made pressable; anything else is read as text.
                  (/^https?:\/\//i.test(a.url) ? (
                    <a className="prj-url" href={a.url} target="_blank" rel="noreferrer">
                      {a.url}
                    </a>
                  ) : (
                    <span className="prj-url">{a.url}</span>
                  ))}
                {a.username && <Secret label="Tên đăng nhập" of={a.name} value={a.username} />}
                {a.password && <Secret label="Mật khẩu" of={a.name} value={a.password} covered />}
                {a.note && <p className="prj-text">{a.note}</p>}
                {tasks.length > 0 && (
                  <ul className="prj-links" aria-label={`Task dùng ${a.name}`}>
                    {tasks.map((t) => (
                      <li key={t.id}>
                        <button type="button" className="link-btn" data-done={t.done || undefined} onClick={() => onOpenTask(t.id)}>
                          {t.title || "(Chưa đặt tên)"}
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </Row>
            );
          })}
        </ul>
      )}
      {editing && (
        <EntityDialog
          title={editing.item ? "Sửa tài khoản" : "Thêm tài khoản"}
          submitLabel={editing.item ? "Lưu" : "Thêm tài khoản"}
          fields={[
            { name: "name", label: "Tên tài khoản" },
            { name: "url", label: "Link" },
            { name: "username", label: "Tên đăng nhập" },
            { name: "password", label: "Mật khẩu", type: "password" },
            { name: "note", label: "Ghi chú", rows: 3 },
          ]}
          initial={editing.item ?? {}}
          onClose={close}
          onSubmit={async (values) => {
            await accounts.save({ ...values, projectId: data.projectId }, editing.item?.id);
            await saved();
          }}
        />
      )}
    </>
  );
}

function Secret({ label, of, value, covered }: { label: string; of: string; value: string; covered?: boolean }) {
  const [shown, setShown] = useState(!covered);
  const [copied, setCopied] = useState<boolean>();

  async function copy() {
    try {
      await navigator.clipboard.writeText(value);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  }

  return (
    <div className="prj-secret">
      <span className="muted">{label}</span>
      <code>{shown ? value : "••••••"}</code>
      {covered && (
        <Button variant="ghost" aria-label={`${shown ? "Ẩn" : "Hiện"} ${label.toLowerCase()} của ${of}`} onClick={() => setShown(!shown)}>
          {shown ? "Ẩn" : "Hiện"}
        </Button>
      )}
      <Button variant="ghost" aria-label={`Sao chép ${label.toLowerCase()} của ${of}`} onClick={() => void copy()}>
        {copied ? "Đã chép" : "Sao chép"}
      </Button>
      {copied === false && (
        <span role="alert" className="err">
          Không chép được, hãy chép tay.
        </span>
      )}
    </div>
  );
}
