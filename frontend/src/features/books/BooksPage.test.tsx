import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { BooksPage } from "./BooksPage";

type B = { id: string; title: string; author: string | null; status: string; note: string | null; category: string | null; createdAt: string };

/** A tiny in-memory backend for books behind fetch. */
function fakeBooks(seed: B[] = [], opts: { failList?: boolean; goneOnWrite?: boolean } = {}) {
  let books: B[] = [...seed];
  let n = 0;
  const respond = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : {};
    const path = new URL(url, "http://localhost").pathname;
    if (path === "/api/v1/book/books") {
      if (method === "GET") return opts.failList ? respond({}, 500) : respond(books);
      if (!String(body.title ?? "").trim()) return respond({ detail: "Tên sách không được để trống", field: "title" }, 400);
      const b: B = {
        id: `new-${++n}`,
        title: body.title.trim(),
        author: body.author?.trim() || null,
        status: body.status || "want",
        note: body.note?.trim() || null,
        category: body.category?.trim() || null,
        createdAt: "2026-12-03T00:00:00Z",
      };
      books = [b, ...books];
      return respond(b, 201);
    }
    const id = path.split("/").pop();
    const i = books.findIndex((x) => x.id === id);
    if (i < 0 || opts.goneOnWrite) {
      books = books.filter((x) => x.id !== id);
      return respond({ detail: "Sách không còn tồn tại" }, 404);
    }
    if (method === "DELETE") {
      books = books.filter((x) => x.id !== id);
      return new Response(null, { status: 204 });
    }
    books[i] = { ...books[i], title: body.title, author: body.author || null, status: body.status, note: body.note || null, category: body.category || null };
    return respond(books[i]);
  });
  vi.stubGlobal("fetch", fetchMock);
  return { fetchMock, current: () => books };
}

const book = (id: string, title: string, status = "want", extra: Partial<B> = {}): B => ({
  id,
  title,
  author: null,
  status,
  note: null,
  category: null,
  createdAt: "2026-12-01T00:00:00Z",
  ...extra,
});

afterEach(() => vi.unstubAllGlobals());

const titles = () => screen.queryAllByRole("listitem").map((li) => li.querySelector(".book-title")?.textContent);

describe("BooksPage", () => {
  it("shows an empty state with a way to add the first book", async () => {
    fakeBooks();
    render(<BooksPage />);
    expect(await screen.findByText(/Chưa có sách nào/)).toBeInTheDocument();
  });

  it("adds a book, defaulting to Muốn đọc, and shows it in the list", async () => {
    const { current } = fakeBooks();
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: /Thêm sách/ }));
    const form = screen.getByRole("form", { name: "Thêm sách" });
    await userEvent.type(within(form).getByLabelText("Tên sách"), "Sapiens");
    await userEvent.type(within(form).getByLabelText(/Tác giả/), "Harari");
    expect(within(form).getByLabelText("Trạng thái")).toHaveValue("want");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sách" }));
    expect(await screen.findByText("Sapiens")).toBeInTheDocument();
    expect(screen.getByText("Harari")).toBeInTheDocument();
    expect(screen.queryByRole("form", { name: "Thêm sách" })).not.toBeInTheDocument();
    expect(current()[0]).toMatchObject({ title: "Sapiens", status: "want" });
  });

  it("names the field when the title is empty and keeps the dialog open", async () => {
    fakeBooks();
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: /Thêm sách/ }));
    await userEvent.click(screen.getByRole("button", { name: "Lưu sách" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Tên sách không được để trống");
    expect(screen.getByRole("form", { name: "Thêm sách" })).toBeInTheDocument();
  });

  it("changes status in the list and the change is saved", async () => {
    const { current } = fakeBooks([book("1", "Dune")]);
    render(<BooksPage />);
    await userEvent.selectOptions(await screen.findByLabelText("Trạng thái của Dune"), "reading");
    await waitFor(() => expect(current()[0].status).toBe("reading"));
    await userEvent.selectOptions(screen.getByLabelText("Trạng thái của Dune"), "done");
    await waitFor(() => expect(current()[0].status).toBe("done"));
    await userEvent.selectOptions(screen.getByLabelText("Trạng thái của Dune"), "want");
    await waitFor(() => expect(current()[0].status).toBe("want"));
  });

  it("writes, shows and clears a note", async () => {
    const { current } = fakeBooks([book("1", "Dune")]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Ghi chú Dune" }));
    await userEvent.type(screen.getByLabelText("Nội dung ghi chú của Dune"), "Cát và gia vị");
    await userEvent.click(screen.getByRole("button", { name: "Lưu ghi chú" }));
    expect(await screen.findByText("Cát và gia vị")).toBeInTheDocument();
    expect(current()[0].note).toBe("Cát và gia vị");
    await userEvent.click(screen.getByRole("button", { name: "Ghi chú Dune" }));
    await userEvent.clear(screen.getByLabelText("Nội dung ghi chú của Dune"));
    await userEvent.click(screen.getByRole("button", { name: "Lưu ghi chú" }));
    await waitFor(() => expect(screen.queryByText("Cát và gia vị")).not.toBeInTheDocument());
    expect(current()[0].note).toBeNull();
  });

  it("filters by status with counts and searches by title in any case", async () => {
    fakeBooks([book("1", "Sapiens"), book("2", "Dune", "reading"), book("3", "Sapphire", "done")]);
    render(<BooksPage />);
    expect(await screen.findByRole("button", { name: "Tất cả (3)" })).toBeInTheDocument();
    expect(titles()).toEqual(["Sapiens", "Dune", "Sapphire"]);
    await userEvent.click(screen.getByRole("button", { name: "Đang đọc (1)" }));
    expect(titles()).toEqual(["Dune"]);
    await userEvent.click(screen.getByRole("button", { name: "Tất cả (3)" }));
    await userEvent.type(screen.getByLabelText("Tìm theo tên"), "SAP");
    expect(titles()).toEqual(["Sapiens", "Sapphire"]);
    await userEvent.click(screen.getByRole("button", { name: "Đã đọc (1)" }));
    expect(titles()).toEqual(["Sapphire"]);
    await userEvent.type(screen.getByLabelText("Tìm theo tên"), "zzz");
    expect(await screen.findByText("Không có sách nào khớp.")).toBeInTheDocument();
  });

  it("edits the title and author", async () => {
    const { current } = fakeBooks([book("1", "Sapien")]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Sửa Sapien" }));
    const form = screen.getByRole("form", { name: "Sửa sách" });
    await userEvent.clear(within(form).getByLabelText("Tên sách"));
    await userEvent.type(within(form).getByLabelText("Tên sách"), "Sapiens");
    await userEvent.type(within(form).getByLabelText(/Tác giả/), "Harari");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    expect(await screen.findByText("Sapiens")).toBeInTheDocument();
    expect(current()[0]).toMatchObject({ title: "Sapiens", author: "Harari" });
  });

  it("asks before deleting, and cancel keeps the book", async () => {
    const { current } = fakeBooks([book("1", "Dune")]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Xóa Dune" }));
    expect(screen.getByText("Xóa sách này? Không khôi phục được.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Hủy" }));
    expect(screen.getByText("Dune")).toBeInTheDocument();
    expect(current()).toHaveLength(1);
    await userEvent.click(screen.getByRole("button", { name: "Xóa Dune" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Dune" }));
    await waitFor(() => expect(screen.queryByText("Dune")).not.toBeInTheDocument());
    expect(current()).toHaveLength(0);
  });

  it("tells the owner when a book is already gone and reloads the list", async () => {
    fakeBooks([book("1", "Dune")], { goneOnWrite: true });
    render(<BooksPage />);
    await userEvent.selectOptions(await screen.findByLabelText("Trạng thái của Dune"), "done");
    await waitFor(() => expect(screen.queryByText("Dune")).not.toBeInTheDocument());
  });

  it("offers a retry when the list cannot load", async () => {
    fakeBooks([], { failList: true });
    render(<BooksPage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Không tải được danh sách sách");
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });

  const inCategory = (id: string, title: string, category: string | null, status = "want") =>
    book(id, title, status, { category });
  const options = (el: Element) => [...el.querySelectorAll("option")].map((o) => o.textContent || o.value);

  it("adds a book with a category, suggesting the ones already used", async () => {
    const { current } = fakeBooks([inCategory("1", "Hanon", "Piano")]);
    render(<BooksPage />);
    await userEvent.click(await screen.findByRole("button", { name: "Thêm sách" }));
    const form = screen.getByRole("form", { name: "Thêm sách" });
    const field = within(form).getByLabelText(/^Loại/);
    expect(options(document.getElementById(field.getAttribute("list")!)!)).toEqual(["Piano"]);
    await userEvent.type(within(form).getByLabelText("Tên sách"), "Refactoring");
    await userEvent.type(field, "Technical");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu sách" }));
    expect(await screen.findByText("Technical", { selector: ".badge" })).toBeInTheDocument();
    expect(current()[0]).toMatchObject({ title: "Refactoring", category: "Technical" });
  });

  it("filters by category together with status and title, including books without one", async () => {
    fakeBooks([
      inCategory("1", "Hanon", "Piano"),
      inCategory("2", "Czerny", "Piano", "done"),
      inCategory("3", "Refactoring", "Technical"),
      inCategory("4", "Dune", null),
    ]);
    render(<BooksPage />);
    const select = await screen.findByLabelText("Lọc theo loại");
    expect(options(select)).toEqual(["Mọi loại", "Piano", "Technical", "Chưa phân loại"]);
    await userEvent.selectOptions(select, "Piano");
    expect(titles()).toEqual(["Hanon", "Czerny"]);
    await userEvent.click(screen.getByRole("button", { name: "Đã đọc (1)" }));
    expect(titles()).toEqual(["Czerny"]);
    await userEvent.type(screen.getByLabelText("Tìm theo tên"), "han");
    expect(screen.getByText("Không có sách nào khớp.")).toBeInTheDocument();
    await userEvent.clear(screen.getByLabelText("Tìm theo tên"));
    await userEvent.click(screen.getByRole("button", { name: "Tất cả (4)" }));
    await userEvent.selectOptions(select, "Chưa phân loại");
    expect(titles()).toEqual(["Dune"]);
  });

  it("hides the category filter until a book has a category", async () => {
    fakeBooks([inCategory("1", "Dune", null)]);
    render(<BooksPage />);
    await screen.findByText("Dune");
    expect(screen.queryByLabelText("Lọc theo loại")).not.toBeInTheDocument();
  });

  it("keeps the category through status, note and title changes", async () => {
    const { current } = fakeBooks([inCategory("1", "Hanon", "Piano")]);
    render(<BooksPage />);
    await userEvent.selectOptions(await screen.findByLabelText("Trạng thái của Hanon"), "reading");
    await waitFor(() => expect(current()[0].status).toBe("reading"));
    expect(current()[0].category).toBe("Piano");
    await userEvent.click(screen.getByRole("button", { name: "Ghi chú Hanon" }));
    await userEvent.type(screen.getByLabelText("Nội dung ghi chú của Hanon"), "bài 1");
    await userEvent.click(screen.getByRole("button", { name: "Lưu ghi chú" }));
    await waitFor(() => expect(current()[0].note).toBe("bài 1"));
    expect(current()[0].category).toBe("Piano");
    await userEvent.click(screen.getByRole("button", { name: "Sửa Hanon" }));
    const form = screen.getByRole("form", { name: "Sửa sách" });
    expect(within(form).getByLabelText(/^Loại/)).toHaveValue("Piano");
    await userEvent.type(within(form).getByLabelText(/Tác giả/), "C.L. Hanon");
    await userEvent.click(within(form).getByRole("button", { name: "Lưu thay đổi" }));
    await waitFor(() => expect(current()[0].author).toBe("C.L. Hanon"));
    expect(current()[0].category).toBe("Piano");
    await userEvent.click(screen.getByRole("button", { name: "Sửa Hanon" }));
    const again = screen.getByRole("form", { name: "Sửa sách" });
    await userEvent.type(within(again).getByLabelText("Tên sách"), " 60");
    await userEvent.click(within(again).getByRole("button", { name: "Lưu thay đổi" }));
    await waitFor(() => expect(current()[0].title).toBe("Hanon 60"));
    expect(current()[0].category).toBe("Piano");
  });

  it("keeps the filter when only the capitals of the filtered category change", async () => {
    fakeBooks([inCategory("1", "Hanon", "piano"), inCategory("2", "Refactoring", "Technical")]);
    render(<BooksPage />);
    await userEvent.selectOptions(await screen.findByLabelText("Lọc theo loại"), "piano");
    await userEvent.click(screen.getByRole("button", { name: "Sửa Hanon" }));
    const field = within(screen.getByRole("form", { name: "Sửa sách" })).getByLabelText(/^Loại/);
    await userEvent.clear(field);
    await userEvent.type(field, "Piano");
    await userEvent.click(screen.getByRole("button", { name: "Lưu thay đổi" }));
    await waitFor(() => expect(screen.getByLabelText("Lọc theo loại")).toHaveDisplayValue("Piano"));
    expect(titles()).toEqual(["Hanon"]);
  });

  it("goes back to every category when the filtered one disappears", async () => {
    fakeBooks([inCategory("1", "Hanon", "Piano"), inCategory("2", "Refactoring", "Technical")]);
    render(<BooksPage />);
    await userEvent.selectOptions(await screen.findByLabelText("Lọc theo loại"), "Piano");
    await userEvent.click(screen.getByRole("button", { name: "Xóa Hanon" }));
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận xóa Hanon" }));
    await waitFor(() => expect(titles()).toEqual(["Refactoring"]));
    expect(screen.getByLabelText("Lọc theo loại")).toHaveDisplayValue("Mọi loại");
  });
});

describe("BooksPage after a change made elsewhere", () => {
  it("loads again and keeps what is being filtered", async () => {
    const backend = fakeBooks([book("1", "Dune")]);
    const { rerender } = render(<BooksPage dataVersion={0} />);
    await screen.findByText("Dune");
    await userEvent.type(screen.getByRole("searchbox", { name: "Tìm theo tên" }), "du");

    backend.current().push(book("2", "Dubliners"));
    rerender(<BooksPage dataVersion={1} />);

    expect(await screen.findByText("Dubliners")).toBeInTheDocument();
    expect(screen.getByRole("searchbox", { name: "Tìm theo tên" })).toHaveValue("du");
  });
});
