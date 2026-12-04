import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { Book } from "./api";
import { BooksPage } from "./BooksPage";
import { openPdf } from "./pdf";

// jsdom cannot draw; pdf.js is replaced by a document of 20 empty pages.
vi.mock("./pdf", () => ({ openPdf: vi.fn() }));
const tenPages = () =>
  Promise.resolve({
    pages: 20,
    close: () => {},
    render: () => ({ done: Promise.resolve(document.createElement("canvas")), cancel: () => {} }),
  });

const book = (extra: Partial<Book> = {}): Book => ({
  id: "b1",
  title: "Dune",
  author: null,
  status: "want",
  note: null,
  category: null,
  createdAt: "2026-12-01T00:00:00Z",
  fileName: null,
  fileSize: null,
  lastPage: null,
  ...extra,
});
const withFile = (extra: Partial<Book> = {}) => book({ fileName: "dune.pdf", fileSize: 10, ...extra });

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function fakeBackend(seed: Book[], opts: { failUpload?: boolean; failPage?: boolean } = {}) {
  let books = [...seed];
  const uploads: string[] = [];
  const pages: number[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? "GET";
      const path = String(url);
      if (path === "/api/v1/book/books" && method === "GET") return json(books);
      if (path.endsWith("/import") || (path.endsWith("/file") && method === "PUT")) {
        if (opts.failUpload) return json({ detail: "Không kết nối được nơi lưu file sách, hãy thử lại sau" }, 503);
        const file = (init!.body as FormData).get("file") as File;
        uploads.push(`${method} ${path} ${file.name}`);
        if (path.endsWith("/import")) books = [withFile({ id: "new", title: file.name.replace(".pdf", ""), fileName: file.name }), ...books];
        else books = books.map((b) => ({ ...b, fileName: file.name, lastPage: null }));
        return json(books[0], 201);
      }
      if (path.endsWith("/file")) return new Response(new Uint8Array([1]));
      if (path.endsWith("/page")) {
        if (opts.failPage) return json({}, 500);
        const { page } = JSON.parse(String(init!.body));
        pages.push(page);
        books = books.map((b) => ({ ...b, lastPage: page }));
        return new Response(null, { status: 204 });
      }
      return json({}, 404);
    }),
  );
  const readElsewhere = (page: number) => (books = books.map((b) => ({ ...b, lastPage: page })));
  return { uploads, pages, readElsewhere };
}

const pdfFile = (name = "Sapiens.pdf", size?: number) => {
  const file = new File(["%PDF-1.7"], name, { type: "application/pdf" });
  if (size) Object.defineProperty(file, "size", { value: size });
  return file;
};

describe("book PDFs", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.mocked(openPdf).mockReset();
  });

  it("imports a PDF as a new book that can be read", async () => {
    const backend = fakeBackend([]);
    render(<BooksPage />);
    await screen.findByText(/Chưa có sách nào/);
    await userEvent.upload(screen.getByTestId("file Import PDF"), pdfFile());
    expect(await screen.findByRole("button", { name: "Đọc Sapiens" })).toBeInTheDocument();
    expect(backend.uploads).toEqual(["POST /api/v1/book/books/import Sapiens.pdf"]);
  });

  it("refuses a wrong or too large file before sending it", async () => {
    const backend = fakeBackend([book()]);
    render(<BooksPage />);
    await screen.findByText("Dune");
    const input = screen.getByTestId("file Import PDF");
    fireEvent.change(input, { target: { files: [new File(["x"], "a.txt", { type: "text/plain" })] } });
    expect(screen.getByRole("alert")).toHaveTextContent("Chỉ nhận file PDF.");
    fireEvent.change(input, { target: { files: [pdfFile("big.pdf", 50 * 1024 * 1024 + 1)] } });
    expect(screen.getByRole("alert")).toHaveTextContent("File tối đa 50 MB.");
    fireEvent.change(screen.getByTestId("file Gắn PDF cho Dune"), { target: { files: [pdfFile("big.pdf", 60 * 1024 * 1024)] } });
    expect(screen.getAllByRole("alert")).toHaveLength(2);
    expect(backend.uploads).toEqual([]);
  });

  it("shows the server's words when an upload fails", async () => {
    fakeBackend([], { failUpload: true });
    render(<BooksPage />);
    await screen.findByText(/Chưa có sách nào/);
    await userEvent.upload(screen.getByTestId("file Import PDF"), pdfFile());
    expect(await screen.findByRole("alert")).toHaveTextContent("Không kết nối được nơi lưu file sách");
    expect(screen.getByRole("button", { name: "Import PDF" })).toBeEnabled();
  });

  it("attaches to a book without a file, and asks before replacing one", async () => {
    const backend = fakeBackend([book()]);
    render(<BooksPage />);
    await screen.findByText("Dune");
    expect(screen.queryByRole("button", { name: "Đọc Dune" })).not.toBeInTheDocument();
    await userEvent.upload(screen.getByTestId("file Gắn PDF cho Dune"), pdfFile("one.pdf"));
    await screen.findByRole("button", { name: "Đọc Dune" });

    await userEvent.upload(screen.getByTestId("file Thay PDF cho Dune"), pdfFile("two.pdf"));
    expect(screen.getByText(/File cũ không khôi phục được/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Hủy" })).toHaveFocus();
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    expect(backend.uploads).toHaveLength(1);

    await userEvent.upload(screen.getByTestId("file Thay PDF cho Dune"), pdfFile("two.pdf"));
    await userEvent.click(screen.getByRole("button", { name: "Thay file" }));
    expect(await screen.findByText(/PDF · two.pdf/)).toBeInTheDocument();
    expect(backend.uploads).toHaveLength(2);
  });

  it("opens at the remembered page, saves page turns and comes back to them", async () => {
    vi.mocked(openPdf).mockImplementation(tenPages);
    const backend = fakeBackend([withFile({ lastPage: 4 })]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đọc Dune" }));
    expect(await screen.findByRole("img", { name: "Trang 4" })).toBeInTheDocument();
    expect(backend.pages).toEqual([]);

    await userEvent.click(screen.getByRole("button", { name: "Trang sau" }));
    await screen.findByRole("img", { name: "Trang 5" });
    await userEvent.keyboard("{ArrowRight}");
    await screen.findByRole("img", { name: "Trang 6" });
    const number = screen.getByRole("textbox", { name: "Số trang" });
    await userEvent.clear(number);
    await userEvent.type(number, "99{Enter}");
    await screen.findByRole("img", { name: "Trang 20" });
    expect(screen.getByRole("button", { name: "Trang sau" })).toBeDisabled();
    await waitFor(() => expect(backend.pages.at(-1)).toBe(20));

    await userEvent.click(screen.getByRole("button", { name: "‹ Danh sách" }));
    expect(await screen.findByText(/đang ở trang 20/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Đọc Dune" }));
    expect(await screen.findByRole("img", { name: "Trang 20" })).toBeInTheDocument();
  });

  it("opens at a page read on another device since the list was loaded", async () => {
    vi.mocked(openPdf).mockImplementation(tenPages);
    const backend = fakeBackend([withFile({ lastPage: 2 })]);
    render(<BooksPage />);
    const read = await screen.findByRole("button", { name: "Đọc Dune" });
    backend.readElsewhere(9);
    await userEvent.click(read);
    expect(await screen.findByRole("img", { name: "Trang 9" })).toBeInTheDocument();
  });

  it("keeps an upload and its failure while a book is being read", async () => {
    vi.mocked(openPdf).mockImplementation(tenPages);
    fakeBackend([withFile()]);
    const inner = globalThis.fetch;
    let fail!: () => void;
    vi.stubGlobal("fetch", (url: string, init?: RequestInit) =>
      url.endsWith("/import")
        ? new Promise<Response>((done) => (fail = () => done(json({ detail: "Tải lên hỏng" }, 503))))
        : inner(url, init),
    );
    render(<BooksPage />);
    await screen.findByText("Dune");
    await userEvent.upload(screen.getByTestId("file Import PDF"), pdfFile());
    await userEvent.click(screen.getByRole("button", { name: "Đọc Dune" }));
    await screen.findByRole("img", { name: "Trang 1" });
    fail();
    await userEvent.click(screen.getByRole("button", { name: "‹ Danh sách" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Tải lên hỏng");
  });

  it("does not call a file broken when it could not be downloaded", async () => {
    fakeBackend([withFile()]);
    const inner = globalThis.fetch;
    vi.stubGlobal("fetch", (url: string, init?: RequestInit) =>
      url.endsWith("/file") ? Promise.reject(new TypeError("Failed to fetch")) : inner(url, init),
    );
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đọc Dune" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được file");
    expect(openPdf).not.toHaveBeenCalled();
  });

  it("keeps reading when the page cannot be saved", async () => {
    vi.mocked(openPdf).mockImplementation(tenPages);
    fakeBackend([withFile()], { failPage: true });
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đọc Dune" }));
    await screen.findByRole("img", { name: "Trang 1" });
    await userEvent.click(screen.getByRole("button", { name: "Trang sau" }));
    expect(await screen.findByText("Chưa lưu được trang đang đọc.")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Trang 2" })).toBeInTheDocument();
  });

  it.each([
    ["PasswordException", "File PDF có mật khẩu nên chưa mở được."],
    ["InvalidPDFException", "Không mở được file PDF, file có thể bị hỏng."],
  ])("says why a file cannot be opened (%s) and lets you go back", async (name, message) => {
    vi.mocked(openPdf).mockRejectedValue(Object.assign(new Error("x"), { name }));
    fakeBackend([withFile()]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Đọc Dune" }));
    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    await userEvent.click(screen.getByRole("button", { name: "‹ Danh sách" }));
    expect(within(await screen.findByRole("list", { name: "Danh sách sách" })).getByText("Dune")).toBeInTheDocument();
  });
});
