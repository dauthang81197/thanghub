import { readdirSync, readFileSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { describe, expect, it } from "vitest";

const SRC = resolve(process.cwd(), "src");

const sources = (readdirSync(SRC, { recursive: true }) as string[]).filter((f) => /\.tsx?$/.test(f) && !/\.test\.tsx?$/.test(f));

/** Every import of a file, relative ones resolved to a path under src. */
const importsOf = (file: string) =>
  [...readFileSync(join(SRC, file), "utf8").matchAll(/(?:from|import)\s+"([^"]+)"/g)].map(([, spec]) =>
    spec.startsWith(".") ? relative(SRC, resolve(SRC, dirname(file), spec)) : spec,
  );

const featureOf = (path: string) => /^features\/([^/]+)/.exec(path)?.[1];

function violations(rule: (file: string, target: string) => boolean) {
  return sources.flatMap((file) => importsOf(file).filter((target) => rule(file, target)).map((target) => `${file} -> ${target}`));
}

describe("frontend layering", () => {
  it("shared does not know about features or the app", () => {
    expect(violations((f, t) => f.startsWith("shared/") && /^(features|app)(\/|$)/.test(t))).toEqual([]);
  });

  it("a feature does not import another feature or the app", () => {
    expect(
      violations((f, t) => !!featureOf(f) && (/^app(\/|$)/.test(t) || (!!featureOf(t) && featureOf(t) !== featureOf(f)))),
    ).toEqual([]);
  });

  it("the app uses a feature only through its index", () => {
    expect(violations((f, t) => f.startsWith("app/") && /^features\/[^/]+\/./.test(t))).toEqual([]);
  });

  it("only shared imports the UI library", () => {
    expect(violations((f, t) => !f.startsWith("shared/") && t.startsWith("@mui/"))).toEqual([]);
  });
});
