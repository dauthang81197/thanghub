/// <reference types="vitest/config" />
import { readdirSync, readFileSync } from "node:fs";
import { defineConfig, type Plugin } from "vite";
import react from "@vitejs/plugin-react";

// Dev: the browser talks to Vite; API and the Google login flow are proxied to the backend,
// so cookies and redirects stay on one origin, exactly like behind nginx in production.
const backend = process.env.BACKEND_URL ?? "http://localhost:8080";

/** pdf.js fetches its decoders, character maps and standard fonts by name, so they are copied as they are. */
function pdfAssets(): Plugin {
  const root = new URL("./node_modules/pdfjs-dist/", import.meta.url);
  const files = () =>
    ["wasm", "cmaps", "standard_fonts"].flatMap((dir) =>
      readdirSync(new URL(`${dir}/`, root))
        .filter((f) => !f.toLowerCase().includes("quickjs"))
        .map((f) => `${dir}/${f}`),
    );
  return {
    name: "pdfjs-assets",
    configureServer(server) {
      server.middlewares.use("/pdfjs", (req, res, next) => {
        const name = files().find((f) => req.url?.split("?")[0] === `/${f}`);
        if (!name) return next();
        if (name.endsWith(".wasm")) res.setHeader("Content-Type", "application/wasm");
        if (name.endsWith(".js")) res.setHeader("Content-Type", "text/javascript");
        res.end(readFileSync(new URL(name, root)));
      });
    },
    generateBundle() {
      for (const name of files()) {
        this.emitFile({ type: "asset", fileName: `pdfjs/${name}`, source: readFileSync(new URL(name, root)) });
      }
    },
  };
}

export default defineConfig({
  plugins: [react(), pdfAssets()],
  server: {
    port: 5173,
    proxy: {
      "/api": backend,
      "/oauth2": backend,
      "/login": backend,
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    setupFiles: ["./src/setup-tests.ts"],
    // The scheduler's drag library imports folders, which only a bundler resolves, not Node.
    server: { deps: { inline: [/@mui\/x-/, /@atlaskit/] } },
  },
});
