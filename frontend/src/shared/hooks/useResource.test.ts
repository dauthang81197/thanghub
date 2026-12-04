import { act, renderHook } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { useResource } from "./useResource";

describe("useResource", () => {
  it("keeps the newest answer, and an overtaken reload settles only once that one is in", async () => {
    const answers: ((value: string) => void)[] = [];
    const load = () => new Promise<string>((resolve) => answers.push(resolve));
    const { result } = renderHook(() => useResource(load));
    let first = false;
    await act(async () => {
      void result.current.reload().then(() => (first = true));
      void result.current.reload();
    });
    await act(async () => answers[1]("old"));
    expect(first).toBe(false);
    expect(result.current.data).toBeNull();
    await act(async () => answers[2]("new"));
    expect(first).toBe(true);
    expect(result.current.data).toBe("new");
    await act(async () => answers[0]("oldest"));
    expect(result.current.data).toBe("new");
  });
});
