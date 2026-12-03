import { Card, EmptyState } from "../../../../shared/ui";
import type { Category } from "../../api";
import { CategoryRow } from "./CategoryRow";

export function CategoryList({ categories, onChanged }: { categories: Category[]; onChanged: () => Promise<void> }) {
  if (categories.length === 0) return <EmptyState message="Chưa có danh mục nào. Tạo danh mục đầu tiên ở trên." />;
  // Archived categories go last, dimmed.
  const ordered = [...categories].sort((a, b) => Number(a.archived) - Number(b.archived));
  return (
    <Card>
      <h3>Danh mục</h3>
      <ul aria-label="Danh sách danh mục" className="catlist">
        {ordered.map((c) => (
          <CategoryRow key={c.id} category={c} onChanged={onChanged} />
        ))}
      </ul>
    </Card>
  );
}
