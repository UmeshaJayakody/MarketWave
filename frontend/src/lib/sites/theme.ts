import type { CSSProperties } from "react";
import type { Theme, ThemeRadius } from "./types";

/**
 * A dealer theme as CSS variables for the site root. They replace the marketplace's design
 * tokens inside the site, so every shared component (buttons, cards, the gallery, the ad
 * page) takes on the dealer's colours, font and corner style with no per-site CSS.
 */
export function themeStyle(theme: Theme): CSSProperties {
  const dark = theme.mode === "dark";
  const neutral = dark
    ? { background: "#0b0f17", foreground: "#f1f5f9", card: "#131a26", muted: "#1c2433", mutedForeground: "#94a3b8", border: "#263042" }
    : { background: "#ffffff", foreground: "#0f172a", card: "#ffffff", muted: "#f1f5f9", mutedForeground: "#64748b", border: "#e2e8f0" };

  return {
    "--background": neutral.background,
    "--foreground": neutral.foreground,
    "--card": neutral.card,
    "--card-foreground": neutral.foreground,
    "--popover": neutral.card,
    "--popover-foreground": neutral.foreground,
    "--muted": neutral.muted,
    "--muted-foreground": neutral.mutedForeground,
    "--secondary": neutral.muted,
    "--secondary-foreground": neutral.foreground,
    "--border": neutral.border,
    "--input": neutral.border,
    "--primary": theme.primary,
    "--primary-foreground": readableOn(theme.primary),
    "--ring": theme.primary,
    "--accent": theme.accent,
    "--accent-foreground": readableOn(theme.accent),
    "--radius": RADIUS[theme.radius],
    "--font-geist-sans": FONT_VARIABLE[theme.font],
    colorScheme: dark ? "dark" : "light",
  } as CSSProperties;
}

const RADIUS: Record<ThemeRadius, string> = { none: "0px", sm: "0.375rem", md: "0.75rem", lg: "1.25rem", full: "2rem" };

/** Set by the fonts loaded in the sites layout (next/font). */
const FONT_VARIABLE: Record<Theme["font"], string> = {
  inter: "var(--font-site-inter)",
  poppins: "var(--font-site-poppins)",
  montserrat: "var(--font-site-montserrat)",
  playfair: "var(--font-site-playfair)",
};

/** Black or white text, whichever contrasts more with the colour (WCAG relative luminance). */
export function readableOn(hex: string): string {
  return luminance(hex) > 0.4 ? "#0f172a" : "#ffffff";
}

export function luminance(hex: string): number {
  const value = hex.replace("#", "");
  const channel = (offset: number) => {
    const c = parseInt(value.slice(offset, offset + 2), 16) / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  };
  return 0.2126 * channel(0) + 0.7152 * channel(2) + 0.0722 * channel(4);
}
