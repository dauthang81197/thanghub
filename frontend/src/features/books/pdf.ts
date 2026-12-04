/** The only file that knows pdf.js. It is loaded the first time a book is opened. */

export type PageRender = { done: Promise<HTMLCanvasElement>; cancel: () => void };
export type Pdf = {
  pages: number;
  /** Draws a page {@code width} CSS pixels wide, sharp on dense screens. */
  render: (page: number, width: number) => PageRender;
  close: () => void;
};

/** Phones refuse canvases much larger than this. */
const MAX_CANVAS_PIXELS = 16_000_000;

export async function openPdf(data: ArrayBuffer): Promise<Pdf> {
  // The legacy build also runs on the older phone browsers.
  const [pdfjs, worker] = await Promise.all([
    import("pdfjs-dist/legacy/build/pdf.mjs"),
    import("pdfjs-dist/legacy/build/pdf.worker.min.mjs?url"),
  ]);
  pdfjs.GlobalWorkerOptions.workerSrc = worker.default;
  // vite.config.ts copies these: decoders for scanned pages, character maps (CJK) and the standard fonts.
  const loading = pdfjs.getDocument({
    data,
    wasmUrl: "/pdfjs/wasm/",
    cMapUrl: "/pdfjs/cmaps/",
    cMapPacked: true,
    standardFontDataUrl: "/pdfjs/standard_fonts/",
  });
  const close = () => void loading.destroy();
  const doc = await loading.promise.catch((e: unknown) => {
    close();
    throw e;
  });

  return {
    pages: doc.numPages,
    close,
    render(number, width) {
      let cancelled = false;
      let task: { cancel: () => void } | undefined;
      const done = (async () => {
        const page = await doc.getPage(number);
        if (cancelled) throw new Error("cancelled");
        const natural = page.getViewport({ scale: 1 });
        const scale = width / natural.width;
        const dense = Math.min(window.devicePixelRatio || 1, Math.sqrt(MAX_CANVAS_PIXELS / (width * natural.height * scale)));
        const viewport = page.getViewport({ scale: scale * dense });
        const canvas = document.createElement("canvas");
        canvas.width = Math.floor(viewport.width);
        canvas.height = Math.floor(viewport.height);
        canvas.style.width = `${Math.floor(width)}px`;
        const rendering = page.render({ canvas, viewport });
        task = rendering;
        await rendering.promise;
        return canvas;
      })();
      return {
        done,
        cancel() {
          cancelled = true;
          task?.cancel();
        },
      };
    },
  };
}
