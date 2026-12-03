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
  // Colours a choice value can carry: text on its tint.
  optGray: "#4f4a63",
  optGrayTint: "#ecebf1",
  optPurple: "#5b32b3",
  optPurpleTint: "#eee8fd",
  optBlue: "#1d4ed8",
  optBlueTint: "#e5edfd",
  optGreen: "#047857",
  optGreenTint: "#e8f6ef",
  optAmber: "#8a4b08",
  optAmberTint: "#fdf0d8",
  optPink: "#a3195b",
  optPinkTint: "#fce8f2",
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
  optGray: "#d0cbe0",
  optGrayTint: "#35303f",
  optPurple: "#cbb8ff",
  optPurpleTint: "#34264f",
  optBlue: "#a8c5ff",
  optBlueTint: "#1d2c4d",
  optGreen: "#6ee7b7",
  optGreenTint: "#10291f",
  optAmber: "#fcd34d",
  optAmberTint: "#33260f",
  optPink: "#f9a8d4",
  optPinkTint: "#3a1a2c",
};

export const radius = { sm: 10, md: 12, lg: 18, full: 99 };
export const font = 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif';
export const PHONE = "@media (max-width: 719px)";

/** The same tokens as CSS variables (`--ink-muted`, …) for the plain stylesheets. */
export const cssVariables = (colors: ColorTokens) =>
  Object.fromEntries(
    Object.entries(colors).map(([name, value]) => [`--${name.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}`, value]),
  );
