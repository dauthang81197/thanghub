import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";
import { errorMessage, FieldError } from "../../../shared/api";
import { Button, ErrorBanner, Skeleton, TextField } from "../../../shared/ui";
import { type Book, fetchPdf } from "../api";
import { openPdf, type Pdf } from "../pdf";
import { usePageSaver } from "../usePageSaver";

const ZOOMS = [0.5, 0.75, 1, 1.25, 1.5, 2, 3];
const FIT = ZOOMS.indexOf(1);

const openProblem = (e: unknown) =>
  e instanceof Error && e.name === "PasswordException"
    ? "File PDF có mật khẩu nên chưa mở được."
    : errorMessage(e, "Không mở được file PDF, file có thể bị hỏng.");

/** Reads one book, a page at a time. {@code onClose} gets a promise that ends when the page is saved. */
export function BookReader({ book, onClose }: { book: Book; onClose: (saved: Promise<void>) => void }) {
  const [pdf, setPdf] = useState<Pdf>();
  const [problem, setProblem] = useState<string>();
  const [page, setPage] = useState(1);
  const [typed, setTyped] = useState("1");
  const [zoom, setZoom] = useState(FIT);
  const [width, setWidth] = useState(0);
  const saver = usePageSaver(book.id);
  const sheet = useRef<HTMLDivElement>(null);
  const startAt = useRef(book.lastPage ?? 1);

  useEffect(() => {
    let gone = false;
    let opened: Pdf | undefined;
    fetchPdf(book.id)
      // Not getting the bytes says nothing about the file being broken.
      .catch((e: unknown) => {
        throw e instanceof FieldError ? e : new FieldError(undefined, "Không tải được file, hãy kiểm tra mạng rồi mở lại.");
      })
      .then(openPdf)
      .then((doc) => {
        if (gone) return doc.close();
        opened = doc;
        const first = Math.min(Math.max(startAt.current, 1), doc.pages);
        setPage(first);
        setTyped(String(first));
        setPdf(doc);
      })
      .catch((e: unknown) => !gone && setProblem(openProblem(e)));
    return () => {
      gone = true;
      opened?.close();
    };
  }, [book.id]);

  // The page fits the width of the reader, also after the phone is turned.
  const measure = useCallback((node: HTMLDivElement | null) => {
    if (!node) return;
    const read = () => setWidth(node.clientWidth || 800);
    read();
    if (typeof ResizeObserver === "undefined") return;
    const watcher = new ResizeObserver(read);
    watcher.observe(node);
    return () => watcher.disconnect();
  }, []);

  useEffect(() => {
    if (!pdf || !width) return;
    let stale = false;
    const drawing = pdf.render(page, width * ZOOMS[zoom]);
    drawing.done.then(
      (canvas) => {
        if (stale) return;
        canvas.setAttribute("role", "img");
        canvas.setAttribute("aria-label", `Trang ${page}`);
        sheet.current?.replaceChildren(canvas);
        setProblem(undefined);
      },
      () => !stale && setProblem(`Không hiển thị được trang ${page}.`),
    );
    return () => {
      stale = true;
      drawing.cancel();
    };
  }, [pdf, page, zoom, width]);

  function go(next: number) {
    if (!pdf) return;
    const target = Math.min(Math.max(next, 1), pdf.pages);
    setTyped(String(target));
    if (target === page) return;
    setPage(target);
    saver.save(target);
    // A new page is read from its top.
    sheet.current?.closest<HTMLElement>(".reader")?.scrollIntoView?.({ block: "start" });
  }

  useEffect(() => {
    function onKey(ev: KeyboardEvent) {
      if (ev.altKey || ev.ctrlKey || ev.metaKey || (ev.target as HTMLElement).closest?.("input, textarea, select")) return;
      if (ev.key === "ArrowLeft") go(page - 1);
      if (ev.key === "ArrowRight") go(page + 1);
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  });

  function jump(ev?: FormEvent) {
    ev?.preventDefault();
    const n = Number(typed);
    if (Number.isInteger(n) && typed.trim() !== "") go(n);
    else setTyped(String(page));
  }

  return (
    <section className="reader" aria-label={`Đọc ${book.title}`}>
      <div className="reader-head">
        <Button variant="ghost" onClick={() => onClose(saver.settled())}>
          ‹ Danh sách
        </Button>
        <h1 className="reader-title">{book.title}</h1>
      </div>

      {pdf && (
        <div className="reader-bar" role="toolbar" aria-label="Điều khiển đọc">
          <Button aria-label="Trang trước" disabled={page <= 1} onClick={() => go(page - 1)}>
            ‹
          </Button>
          <form className="reader-page" onSubmit={jump}>
            <TextField aria-label="Số trang" inputMode="numeric" value={typed} onValueChange={setTyped} onBlur={() => jump()} />
            <span>/ {pdf.pages}</span>
          </form>
          <Button aria-label="Trang sau" disabled={page >= pdf.pages} onClick={() => go(page + 1)}>
            ›
          </Button>
          <Button aria-label="Thu nhỏ" disabled={zoom === 0} onClick={() => setZoom(zoom - 1)}>
            −
          </Button>
          <Button aria-label="Vừa bề ngang" onClick={() => setZoom(FIT)}>
            {Math.round(ZOOMS[zoom] * 100)}%
          </Button>
          <Button aria-label="Phóng to" disabled={zoom === ZOOMS.length - 1} onClick={() => setZoom(zoom + 1)}>
            +
          </Button>
        </div>
      )}

      {saver.failed && (
        <p role="status" className="reader-note">
          Chưa lưu được trang đang đọc.
        </p>
      )}
      {problem && <ErrorBanner>{problem}</ErrorBanner>}
      {!pdf && !problem && <Skeleton />}
      <div className="reader-scroll" ref={measure}>
        <div className="reader-sheet" ref={sheet} />
      </div>
    </section>
  );
}
