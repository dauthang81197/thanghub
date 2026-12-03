import { Skeleton } from "../../../../shared/ui";
import type { Category } from "../../api";
import { CategoryForm } from "./CategoryForm";
import { CategoryList } from "./CategoryList";

export function CategoriesTab({
  categories,
  loaded,
  loadError,
  onChanged,
}: {
  categories: Category[];
  loaded: boolean;
  loadError: boolean;
  onChanged: () => Promise<void>;
}) {
  return (
    <div className="categories">
      <CategoryForm onCreated={onChanged} />
      {loaded ? <CategoryList categories={categories} onChanged={onChanged} /> : !loadError && <Skeleton />}
    </div>
  );
}
