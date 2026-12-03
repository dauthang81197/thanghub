import { useState } from "react";
import { errorMessage } from "../../../../shared/api";
import { Badge, Button, FormError, TextField } from "../../../../shared/ui";
import { type Category, renameCategory, setCategoryArchived } from "../../api";

export function CategoryRow({ category, onChanged }: { category: Category; onChanged: () => Promise<void> }) {
  const [editing, setEditing] = useState(false);
  const [name, setName] = useState(category.name);
  const [error, setError] = useState<string>();

  async function run(action: () => Promise<unknown>, after?: () => void) {
    try {
      await action();
      setError(undefined);
      after?.();
      await onChanged();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  function stopEditing() {
    setEditing(false);
    setName(category.name);
    setError(undefined);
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
              stopEditing();
            }
          }}
        >
          <TextField aria-label={`Tên mới của ${category.name}`} value={name} autoFocus onValueChange={setName} />
          <Button type="submit" variant="primary">
            Lưu tên
          </Button>
          <Button variant="ghost" onClick={stopEditing}>
            Hủy
          </Button>
        </form>
      ) : (
        <>
          <span className="cat-name">{category.name}</span>
          {category.archived && <Badge tone="muted" label="(đã lưu trữ)" />}
          <span className="acts">
            <Button variant="ghost" aria-label={`Đổi tên ${category.name}`} onClick={() => setEditing(true)}>
              Đổi tên
            </Button>
            <Button
              variant="ghost"
              aria-label={`${category.archived ? "Bỏ lưu trữ" : "Lưu trữ"} ${category.name}`}
              onClick={() => void run(() => setCategoryArchived(category.id, !category.archived))}
            >
              {category.archived ? "Bỏ lưu trữ" : "Lưu trữ"}
            </Button>
          </span>
        </>
      )}
      <FormError message={error && `Danh mục: ${error}`} className="wide" />
    </li>
  );
}
