import { createTheme } from "@mui/material/styles";
import { type ColorTokens, cssVariables, dark, font, light, PHONE, radius } from "./tokens";

const palette = (c: ColorTokens) => ({
  primary: { main: c.primary, contrastText: c.primaryFg },
  success: { main: c.income, contrastText: c.primaryFg },
  error: { main: c.expense, contrastText: c.primaryFg },
  warning: { main: c.warn, contrastText: c.primaryFg },
  background: { default: c.canvas, paper: c.surface },
  text: { primary: c.ink, secondary: c.inkMuted },
  divider: c.border,
});

const focusRing = { outline: "2px solid var(--ring)", outlineOffset: 2 };

export const theme = createTheme({
  // Light or dark follows the device.
  cssVariables: { colorSchemeSelector: "media" },
  colorSchemes: { light: { palette: palette(light) }, dark: { palette: palette(dark) } },
  shape: { borderRadius: radius.md },
  typography: {
    fontFamily: font,
    body1: { fontSize: 15, lineHeight: 1.5, letterSpacing: 0 },
    button: { fontSize: 14, fontWeight: 600, textTransform: "none", letterSpacing: 0 },
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        ":root": { ...cssVariables(light) },
        "@media (prefers-color-scheme: dark)": { ":root": cssVariables(dark) },
        ":focus-visible": focusRing,
      },
    },
    MuiButtonBase: { styleOverrides: { root: { "&.Mui-focusVisible": focusRing } } },
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: {
        root: { height: 36, minWidth: 0, padding: "0 16px", borderRadius: radius.full, [PHONE]: { height: 44 } },
        outlined: { borderColor: "var(--border)", backgroundColor: "var(--surface)" },
        sizeSmall: { height: 32, padding: "0 10px", [PHONE]: { height: 44 } },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          backgroundColor: "var(--surface)",
          borderRadius: radius.md,
          fontSize: 15,
          // The field border below must not hide which field has the focus, or which one is wrong.
          "&.Mui-focused .MuiOutlinedInput-notchedOutline": { borderColor: "var(--ring)", borderWidth: 2 },
          "&.Mui-error .MuiOutlinedInput-notchedOutline": { borderColor: "var(--expense)" },
        },
        notchedOutline: { borderColor: "var(--field-border)" },
        input: {
          height: 36,
          boxSizing: "border-box",
          padding: "0 12px",
          // Below 16px iOS zooms the page on focus.
          [PHONE]: { height: 44, fontSize: 16 },
        },
        multiline: { padding: "8px 12px", "& textarea": { height: "auto", padding: 0, resize: "vertical" } },
      },
    },
    MuiFormLabel: {
      styleOverrides: { root: { fontSize: 13, fontWeight: 500, color: "var(--ink)", marginBottom: 6, "&.Mui-focused, &.Mui-error": { color: "var(--ink)" } } },
    },
    MuiFormHelperText: { styleOverrides: { root: { margin: "6px 0 0", fontSize: 12 } } },
    MuiPaper: { styleOverrides: { outlined: { borderColor: "var(--border)", borderRadius: radius.lg } } },
    MuiDialog: {
      styleOverrides: {
        paper: {
          width: 480,
          maxWidth: "100%",
          margin: 16,
          padding: 24,
          borderRadius: radius.lg,
          border: "1px solid var(--border)",
          backgroundImage: "none",
          [PHONE]: { width: "100%", margin: 0, maxHeight: "90%", alignSelf: "flex-end", borderRadius: `${radius.lg}px ${radius.lg}px 0 0` },
        },
      },
    },
    MuiAlert: { styleOverrides: { root: { borderRadius: radius.md, fontSize: 14, alignItems: "center" }, message: { flex: 1 } } },
  },
});
