import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { PrivacyProvider } from "../../shared/privacy";
import { ChatBubble } from ".";

afterEach(() => vi.unstubAllGlobals());

describe("chat while the salary is covered", () => {
  it("asks for the code, and takes the conversation off the page when covered again", async () => {
    const calls: string[] = [];
    vi.stubGlobal("fetch", vi.fn(async (url: string) => {
      calls.push(url);
      if (url === "/api/v1/privacy/unlock") return new Response(null, { status: 204 });
      return new Response(
        JSON.stringify({ messages: [{ id: "m1", text: "tháng này thu bao nhiêu", reply: "Thu 31.234.567 ₫", hasImage: false, changes: [], status: "none", statusNote: null, createdAt: "2026-12-04T00:00:00Z" }], hasMore: false }),
        { headers: { "Content-Type": "application/json" } },
      );
    }));
    render(
      <PrivacyProvider scope="expense">
        <ChatBubble onChanged={() => {}} />
      </PrivacyProvider>,
    );

    await userEvent.click(screen.getByRole("button", { name: "Mở trợ lý" }));
    const dialog = await screen.findByRole("dialog", { name: "Nhập mã PIN" });
    expect(calls).toEqual([]);
    await userEvent.type(within(dialog).getByLabelText("Mã PIN"), "424242");
    await userEvent.click(within(dialog).getByRole("button", { name: "Mở" }));
    expect(await screen.findByText(/31\.234\.567/)).toBeInTheDocument();

    await userEvent.type(screen.getByRole("textbox"), "dở dang");
    act(() => void window.dispatchEvent(new Event("blur")));
    expect(document.body.textContent).not.toContain("31.234.567");
    expect(screen.getByRole("button", { name: "Mở trợ lý" })).toBeInTheDocument();
    expect(screen.getByRole("textbox", { hidden: true })).toHaveValue("dở dang");
  });
});
