/** Design tokens, the only place colours are written. See ux-system-thanghub/DESIGN.md. */
export const light = {
  canvas: "#f7f5fd",
  surface: "#ffffff",
  border: "#e8e3f6",
  fieldBorder: "#8a82a8",
  ink: "#221c38",
  inkMuted: "#625b7a",
  primary: "#6d3fd1",
  primaryFg: "#ffffff",
  primaryTint: "#eee8fd",
  income: "#047857",
  incomeTint: "#e8f6ef",
  expense: "#b91c1c",
  expenseTint: "#fdecec",
  warn: "#b45309",
  warnTint: "#fef3e2",
  ring: "#6d3fd1",
};

export type ColorTokens = typeof light;

export const dark: ColorTokens = {
  canvas: "#110e1a",
  surface: "#1b1727",
  border: "#312a45",
  fieldBorder: "#756b98",
  ink: "#eeeaf8",
  inkMuted: "#a9a1c0",
  primary: "#b79cff",
  primaryFg: "#1c1033",
  primaryTint: "#2a2142",
  income: "#34d399",
  incomeTint: "#10291f",
  expense: "#f87171",
  expenseTint: "#33181a",
  warn: "#fbbf24",
  warnTint: "#33260f",
  ring: "#b79cff",
};

export const radius = { sm: 10, md: 12, lg: 18, full: 99 };
export const font = 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif';
export const PHONE = "@media (max-width: 719px)";

/** The same tokens as CSS variables (`--ink-muted`, …) for the plain stylesheets. */
export const cssVariables = (colors: ColorTokens) =>
  Object.fromEntries(
    Object.entries(colors).map(([name, value]) => [`--${name.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}`, value]),
  );
