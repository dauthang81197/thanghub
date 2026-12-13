import { Button } from "../../../shared/ui";
import { PAGE_SIZES } from "../filtering";

/** Moves between the pages of the list and sets how many rows a page holds. */
export function Pager({
  page,
  pages,
  size,
  total,
  onPage,
  onSize,
}: {
  page: number;
  pages: number;
  size: number;
  total: number;
  onPage: (page: number) => void;
  onSize: (size: number) => void;
}) {
  const first = total === 0 ? 0 : (page - 1) * size + 1;
  const last = Math.min(page * size, total);
  return (
    <nav className="pager" aria-label="Phân trang">
      <span className="pager-count" role="status">
        {first}–{last} / {total} task
      </span>
      <div className="pager-size" role="group" aria-label="Số dòng mỗi trang">
        {PAGE_SIZES.map((n) => (
          <button key={n} type="button" className="tag-chip" aria-pressed={n === size} onClick={() => onSize(n)}>
            {n}
          </button>
        ))}
      </div>
      <Button disabled={page <= 1} onClick={() => onPage(page - 1)} aria-label="Trang trước">
        ‹
      </Button>
      <span className="pager-page">
        Trang {page} / {pages}
      </span>
      <Button disabled={page >= pages} onClick={() => onPage(page + 1)} aria-label="Trang sau">
        ›
      </Button>
    </nav>
  );
}
