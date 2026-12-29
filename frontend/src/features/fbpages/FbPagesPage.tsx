import { type ReactNode, useState } from "react";
import { useOnBump } from "../../shared/hooks/useOnBump";
import { useResource } from "../../shared/hooks/useResource";
import { Button, EmptyState, EntityDialog, ErrorBanner, PageHeader, Row, Skeleton } from "../../shared/ui";
import { type FbPage, listFbPages, removeFbPage, saveFbPage } from "./api";
import "./fbpages.css";

/**
 * `/pages` is the list of Facebook pages; `/pages?page=<id>` is one of them with its tasks. The task table belongs
 * to another feature, so the app gives it as `tasks`.
 */
export function FbPagesPage({
  search,
  onGo,
  tasks,
  dataVersion,
}: {
  search: string;
  onGo: (query: string) => void;
  tasks: (fbPageId: string) => ReactNode;
  dataVersion: number;
}) {
  const openId = new URLSearchParams(search).get("page");
  const { data, loadError, reload } = useResource(listFbPages);
  useOnBump(dataVersion, () => void reload());
  const [editing, setEditing] = useState<{ item?: FbPage }>();
  const [error, setError] = useState<string>();
  const changed = async () => {
    setError(undefined);
    await reload();
  };
  const add = () => setEditing({});
  const open = data?.find((p) => p.id === openId);
  const failed = loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách page, hãy thử lại.</ErrorBanner>;

  if (data === null) return <section className="fbpages">{failed || <Skeleton />}</section>;

  if (open) {
    return (
      <section className="fbpages">
        <Button variant="ghost" className="fbp-back" onClick={() => onGo("")}>
          ← Danh sách page
        </Button>
        <PageHeader title={open.name} />
        {failed}
        <Link url={open.url} />
        {open.note && <p className="fbp-text muted">{open.note}</p>}
        <div key={open.id}>{tasks(open.id)}</div>
      </section>
    );
  }

  return (
    <section className="fbpages">
      <PageHeader title="Page Facebook" action={{ label: "Thêm page", onClick: add }} />
      {failed}
      {error && <ErrorBanner>{error}</ErrorBanner>}
      {openId && <ErrorBanner>Page này không còn nữa.</ErrorBanner>}
      {data.length === 0 ? (
        <EmptyState message="Chưa có page nào." action={{ label: "Thêm page", onClick: add }} />
      ) : (
        <ul className="row-list">
          {data.map((p) => (
            <Row
              key={p.id}
              name={p.name}
              question="Xóa page này? Task của nó vẫn được giữ."
              onEdit={() => setEditing({ item: p })}
              onDelete={async () => {
                await removeFbPage(p.id);
                await changed();
              }}
              onError={setError}
              actions={
                <Button onClick={() => onGo(`?page=${p.id}`)} aria-label={`Mở ${p.name}`}>
                  Mở
                </Button>
              }
            >
              <button type="button" className="fbp-name" onClick={() => onGo(`?page=${p.id}`)}>
                {p.name}
              </button>
              <Link url={p.url} />
              {p.note && <p className="fbp-text">{p.note}</p>}
            </Row>
          ))}
        </ul>
      )}
      {editing && (
        <EntityDialog
          title={editing.item ? "Sửa page" : "Thêm page"}
          submitLabel={editing.item ? "Lưu" : "Thêm page"}
          fields={[
            { name: "name", label: "Tên page" },
            { name: "url", label: "Link page" },
            { name: "note", label: "Ghi chú", rows: 3 },
          ]}
          initial={editing.item ?? {}}
          onClose={() => setEditing(undefined)}
          onSubmit={async (values) => {
            await saveFbPage(values, editing.item?.id);
            setEditing(undefined);
            await changed();
          }}
        />
      )}
    </section>
  );
}

function Link({ url }: { url: string | null }) {
  if (!url) return null;
  return (
    <a className="fbp-url" href={url} target="_blank" rel="noopener noreferrer">
      {url}
    </a>
  );
}
