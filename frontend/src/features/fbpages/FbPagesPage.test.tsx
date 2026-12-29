import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { FbPagesPage } from "./FbPagesPage";

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function fakePages() {
  const sent: unknown[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (_url: string, init?: RequestInit) => {
      if (init?.method === "POST") {
        sent.push(JSON.parse(String(init.body)));
        return json({ id: "new" }, 201);
      }
      return json([{ id: "p", name: "Shop", url: "https://facebook.com/shop", note: null, createdAt: "" }]);
    }),
  );
  return sent;
}

const show = (search = "", onGo = vi.fn()) =>
  render(<FbPagesPage search={search} onGo={onGo} tasks={(id) => <p>task của {id}</p>} dataVersion={0} />);

afterEach(() => vi.unstubAllGlobals());

describe("FbPagesPage", () => {
  it("lists the pages and opens one", async () => {
    fakePages();
    const onGo = vi.fn();
    show("", onGo);
    await userEvent.click(await screen.findByRole("button", { name: "Mở Shop" }));
    expect(onGo).toHaveBeenCalledWith("?page=p");
    expect(screen.getByRole("link", { name: "https://facebook.com/shop" })).toBeInTheDocument();
  });

  it("shows an opened page with its tasks", async () => {
    fakePages();
    show("?page=p");
    expect(await screen.findByRole("heading", { level: 1, name: "Shop" })).toBeInTheDocument();
    expect(screen.getByText("task của p")).toBeInTheDocument();
  });

  it("adds a page", async () => {
    const sent = fakePages();
    show();
    await userEvent.click(await screen.findByRole("button", { name: "Thêm page" }));
    const dialog = screen.getByRole("dialog");
    await userEvent.type(within(dialog).getByRole("textbox", { name: "Tên page" }), "Quán");
    await userEvent.click(within(dialog).getByRole("button", { name: "Thêm page" }));
    expect(sent).toEqual([{ name: "Quán", url: "", note: "" }]);
  });
});
