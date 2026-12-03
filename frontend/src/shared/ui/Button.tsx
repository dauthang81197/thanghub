import MuiButton, { type ButtonProps as MuiButtonProps } from "@mui/material/Button";

const VARIANTS = {
  primary: { variant: "contained", color: "primary", size: "medium" },
  secondary: { variant: "outlined", color: "inherit", size: "medium" },
  ghost: { variant: "text", color: "inherit", size: "small" },
  danger: { variant: "contained", color: "error", size: "small" },
} as const;

export type ButtonProps = Omit<MuiButtonProps, "variant" | "color"> & { variant?: keyof typeof VARIANTS };

/** The only button of the app: pick an intent, not a look. Never submits a form unless asked to. */
export function Button({ variant = "secondary", type = "button", ...props }: ButtonProps) {
  return <MuiButton {...VARIANTS[variant]} type={type} {...props} />;
}
