import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { GooglePanel } from "./components/GooglePanel";

type Status = { configured: boolean; connected: boolean; broken: boolean; waiting: number };

const respond = (body: unknown, status = 200) =>
  new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

function backend(start: Partial<Status>) {
  let state: Status = { configured: true, connected: false, broken: false, waiting: 0, ...start };
  const mock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? "GET";
    if (url.endsWith("/connect")) return respond({ url: "https://accounts.google.com/consent" });
    if (method === "DELETE") {
      state = { ...state, connected: false };
      return respond(null, 204);
    }
    return respond(state);
  });
  vi.stubGlobal("fetch", mock);
  return mock;
}

afterEach(() => {
  vi.unstubAllGlobals();
  window.history.pushState({}, "", "/");
});

describe("GooglePanel", () => {
  it("goes to Google's consent page to connect", async () => {
    backend({});
    const leave = vi.fn();
    render(<GooglePanel leave={leave} />);
    await userEvent.click(await screen.findByRole("button", { name: "Kết nối Google Calendar" }));
    await waitFor(() => expect(leave).toHaveBeenCalledWith("https://accounts.google.com/consent"));
  });

  it("says what is waiting, and asks before disconnecting", async () => {
    const mock = backend({ connected: true, waiting: 2 });
    render(<GooglePanel />);
    expect(await screen.findByText(/còn 2 thay đổi đang chờ đẩy/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Ngắt kết nối" }));
    expect(mock.mock.calls.some(([, init]) => init?.method === "DELETE")).toBe(false);
    await userEvent.click(screen.getByRole("button", { name: "Xác nhận ngắt" }));
    expect(await screen.findByText("Google Calendar: chưa kết nối.")).toBeInTheDocument();
  });

  it("asks to connect again when access was lost", async () => {
    backend({ connected: true, broken: true });
    render(<GooglePanel />);
    expect(await screen.findByRole("button", { name: "Kết nối lại" })).toBeInTheDocument();
  });

  it("explains a connect that did not work", async () => {
    window.history.pushState({}, "", "/calendar?google=failed");
    backend({});
    render(<GooglePanel />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Chưa kết nối được");
  });

  it("shows nothing when the server has no Google client", async () => {
    const mock = backend({ configured: false });
    const { container } = render(<GooglePanel />);
    await waitFor(() => expect(mock).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });
});
