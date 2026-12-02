import { useState } from "react";
import { type Category, FieldError, renameCategory, setCategoryArchived } from "./expenseApi";

export default function CategoryManager({
  categories,
  onChanged,
}: {
  categories: Category[];
  onChanged: () => Promise<void>;
}) {
  if (categories.length === 0) return null;
  return (
    <div>
      <h3>Danh mục</h3>
      <ul aria-label="Danh sách danh mục">
        {categories.map((c) => (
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
    <li>
      {editing ? (
        <>
          <input aria-label={`Tên mới của ${category.name}`} value={name} onChange={(e) => setName(e.target.value)} />
          <button type="button" onClick={() => run(() => renameCategory(category.id, name), () => setEditing(false))}>
            Lưu tên
          </button>
          <button
            type="button"
            onClick={() => {
              setEditing(false);
              setName(category.name);
              setError(null);
            }}
          >
            Hủy
          </button>
        </>
      ) : (
        <>
          <span>{category.name}</span>
          {category.archived && <em> (đã lưu trữ)</em>}{" "}
          <button type="button" aria-label={`Đổi tên ${category.name}`} onClick={() => setEditing(true)}>
            Đổi tên
          </button>
          <button
            type="button"
            aria-label={`${category.archived ? "Bỏ lưu trữ" : "Lưu trữ"} ${category.name}`}
            onClick={() => run(() => setCategoryArchived(category.id, !category.archived))}
          >
            {category.archived ? "Bỏ lưu trữ" : "Lưu trữ"}
          </button>
        </>
      )}
      {error && <p role="alert">Danh mục: {error}</p>}
    </li>
  );
}
