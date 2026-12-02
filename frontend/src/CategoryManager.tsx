import { useState } from "react";
import { type Category, FieldError, renameCategory, setCategoryArchived } from "./expenseApi";

export default function CategoryManager({
  categories,
  onChanged,
}: {
  categories: Category[];
  onChanged: () => Promise<void>;
}) {
  if (categories.length === 0) {
    return (
      <div className="card empty">
        <p>Chưa có danh mục nào. Tạo danh mục đầu tiên ở trên.</p>
      </div>
    );
  }
  // Archived categories go last, dimmed.
  const ordered = [...categories].sort((a, b) => Number(a.archived) - Number(b.archived));
  return (
    <div className="card">
      <h3>Danh mục</h3>
      <ul aria-label="Danh sách danh mục" className="catlist">
        {ordered.map((c) => (
          <CategoryRow key={c.id} category={c} onChanged={onChanged} />
        ))}
      </ul>
    </div>
  );
}

function CategoryRow({ category, onChanged }: { category: Category; onChanged: () => Promise<void> }) {
  const [editing, setEditing] = useState(false);
  const [name, setName] = useState(category.name);
  const [error, setError] = useState<string | null>(null);

  async function run(action: () => Promise<unknown>, after?: () => void) {
    try {
      await action();
      setError(null);
      after?.();
      await onChanged();
    } catch (e) {
      setError(e instanceof FieldError ? e.message : "Có lỗi xảy ra, hãy thử lại.");
    }
  }

  return (
    <li className={category.archived ? "catrow archived" : "catrow"}>
      {editing ? (
        <form
          className="inline"
          onSubmit={(ev) => {
            ev.preventDefault();
            void run(() => renameCategory(category.id, name), () => setEditing(false));
          }}
          onKeyDown={(e) => {
            if (e.key === "Escape") {
              e.stopPropagation();
              setEditing(false);
              setName(category.name);
              setError(null);
            }
          }}
        >
          <input
            className="input"
            aria-label={`Tên mới của ${category.name}`}
            value={name}
            autoFocus
            onChange={(e) => setName(e.target.value)}
          />
          <button type="submit" className="btn primary">
            Lưu tên
          </button>
          <button
            type="button"
            className="btn ghost"
            onClick={() => {
              setEditing(false);
              setName(category.name);
              setError(null);
            }}
          >
            Hủy
          </button>
        </form>
      ) : (
        <>
          <span className="cat-name">{category.name}</span>
          {category.archived && <span className="badge archived">(đã lưu trữ)</span>}
          <span className="acts shown">
            <button type="button" className="btn ghost" aria-label={`Đổi tên ${category.name}`} onClick={() => setEditing(true)}>
              Đổi tên
            </button>
            <button
              type="button"
              className="btn ghost"
              aria-label={`${category.archived ? "Bỏ lưu trữ" : "Lưu trữ"} ${category.name}`}
              onClick={() => run(() => setCategoryArchived(category.id, !category.archived))}
            >
              {category.archived ? "Bỏ lưu trữ" : "Lưu trữ"}
            </button>
          </span>
        </>
      )}
      {error && (
        <p role="alert" className="err wide">
          Danh mục: {error}
        </p>
      )}
    </li>
  );
}
