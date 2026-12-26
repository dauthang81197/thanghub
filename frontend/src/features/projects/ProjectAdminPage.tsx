import { useState } from "react";
import { useResource } from "../../shared/hooks/useResource";
import { Button, EmptyState, ErrorBanner, PageHeader, Skeleton } from "../../shared/ui";
import { listProjects, type Project, projects } from "./api";
import { EntityDialog } from "./EntityDialog";
import { Row } from "./Row";
import "./projects.css";

/** Cấu hình › Dự án: add, rename and delete projects. `onChanged` lets the menu follow. */
export function ProjectAdminPage({ onOpen, onChanged }: { onOpen: (id: string) => void; onChanged: () => void }) {
  const { data, loadError, reload } = useResource(listProjects);
  const [editing, setEditing] = useState<{ project?: Project }>();
  const [error, setError] = useState<string>();
  const changed = async () => {
    setError(undefined);
    await reload();
    onChanged();
  };
  const add = () => setEditing({});

  return (
    <section className="projects" aria-busy={data === null && !loadError}>
      <PageHeader title="Cấu hình dự án" action={{ label: "Thêm dự án", onClick: add }} />
      {loadError && <ErrorBanner onRetry={() => void reload()}>Không tải được danh sách dự án, hãy thử lại.</ErrorBanner>}
      {error && <ErrorBanner>{error}</ErrorBanner>}
      {data === null ? (
        !loadError && <Skeleton />
      ) : data.length === 0 ? (
        <EmptyState message="Chưa có dự án nào." action={{ label: "Thêm dự án", onClick: add }} />
      ) : (
        <ul className="prj-list">
          {data.map((p) => (
            <Row
              key={p.id}
              name={p.name}
              question="Xóa dự án cùng chiến lược, mục tiêu và tài khoản của nó? Task vẫn được giữ."
              onEdit={() => setEditing({ project: p })}
              onDelete={async () => {
                await projects.remove(p.id);
                await changed();
              }}
              onError={setError}
              actions={
                <Button onClick={() => onOpen(p.id)} aria-label={`Mở ${p.name}`}>
                  Mở
                </Button>
              }
            >
              <strong>{p.name}</strong>
              {p.description && <p className="prj-text">{p.description}</p>}
            </Row>
          ))}
        </ul>
      )}
      {editing && (
        <EntityDialog
          title={editing.project ? "Sửa dự án" : "Thêm dự án"}
          submitLabel={editing.project ? "Lưu" : "Thêm dự án"}
          fields={[
            { name: "name", label: "Tên dự án" },
            { name: "description", label: "Mô tả", rows: 3 },
          ]}
          initial={editing.project ?? {}}
          onClose={() => setEditing(undefined)}
          onSubmit={async (values) => {
            await projects.save(values, editing.project?.id);
            setEditing(undefined);
            await changed();
          }}
        />
      )}
    </section>
  );
}
