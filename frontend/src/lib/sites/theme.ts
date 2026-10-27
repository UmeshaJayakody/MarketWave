import type { CSSProperties } from "react";
import type { Theme, ThemeRadius } from "./types";

/** The marketplace's own neutrals, so a dealer site sits in the same family of whites and near-blacks. */
const NEUTRALS = {
  light: {
    background: "#ffffff", foreground: "#111214", card: "#ffffff", popover: "#ffffff", subtle: "#f6f6f4",
    muted: "#f1f1ef", mutedForeground: "#5c5e64", border: "#e7e7e4", borderStrong: "#d0d0cc", input: "#cfcfcb",
    destructive: "#c42b1c", success: "#1a7a4c", warning: "#9a6700", chartGrid: "#ebebe8", night: "#0e0f10",
    nightRaised: "#17181a", nightBorder: "#2a2b2e",
    shadow: "0 1px 2px rgb(17 18 20 / 0.06), 0 12px 32px -8px rgb(17 18 20 / 0.18)",
  },
  dark: {
    background: "#111214", foreground: "#eeeeec", card: "#18191c", popover: "#1c1d20", subtle: "#141517",
    muted: "#1f2023", mutedForeground: "#a2a3a9", border: "#26272b", borderStrong: "#3a3b40", input: "#3a3b40",
    destructive: "#ff6b55", success: "#3fbf7f", warning: "#e5a83a", chartGrid: "#2a2b2e", night: "#060607",
    nightRaised: "#121315", nightBorder: "#232428",
    shadow: "0 0 0 1px rgb(255 255 255 / 0.06), 0 16px 40px -8px rgb(0 0 0 / 0.6)",
  },
} as const;

const NEAR_BLACK = "#111214";
const WHITE = "#ffffff";

/**
 * A dealer theme as CSS variables for the site root. They replace every marketplace design
 * token inside the site (colours, the dark bands, shadows, corners and font), so shared
 * components (buttons, cards, the gallery, the ad page) take on the dealer's look and none of
 * the marketplace's orange leaks in.
 */
export function themeStyle(theme: Theme): CSSProperties {
  const mode = theme.mode === "dark" ? "dark" : "light";
  const n = NEUTRALS[mode];
  // The accent plays the marketplace's "brand" part: hairlines, glows and highlights on dark bands.
  const brand = textSafe(theme.accent, n.night);

  return {
    "--background": n.background,
    "--foreground": n.foreground,
    "--card": n.card,
    "--card-foreground": n.foreground,
    "--popover": n.popover,
    "--popover-foreground": n.foreground,
    "--subtle": n.subtle,
    "--muted": n.muted,
    "--muted-foreground": n.mutedForeground,
    "--secondary": n.muted,
    "--secondary-foreground": n.foreground,
    "--border": n.border,
    "--border-strong": n.borderStrong,
    "--input": n.input,
    "--primary": theme.primary,
    "--primary-foreground": readableOn(theme.primary),
    "--primary-text": textSafe(theme.primary, n.background),
    "--ring": textSafe(theme.primary, n.background, 3),
    "--accent": theme.accent,
    "--accent-foreground": readableOn(theme.accent),
    "--destructive": n.destructive,
    "--destructive-foreground": readableOn(n.destructive),
    "--success": n.success,
    "--warning": n.warning,
    "--brand": brand,
    "--brand-foreground": readableOn(brand),
    "--night": n.night,
    "--night-raised": n.nightRaised,
    "--night-foreground": "#f3f2ee",
    "--night-muted": "#8f8e89",
    "--night-subtle": "#c9c8c2",
    "--night-border": n.nightBorder,
    "--overlay-shadow": n.shadow,
    "--chart": theme.primary,
    "--chart-grid": n.chartGrid,
    "--radius": RADIUS[theme.radius],
    "--font-brand": FONT_VARIABLE[theme.font] ?? FONT_VARIABLE.inter,
    colorScheme: mode,
  } as CSSProperties;
}

/** The page background for a theme, for the browser's toolbar colour. */
export function themeBackground(theme: Theme): string {
  return NEUTRALS[theme.mode === "dark" ? "dark" : "light"].background;
}

const RADIUS: Record<ThemeRadius, string> = { none: "0px", sm: "0.375rem", md: "0.75rem", lg: "1.25rem", full: "2rem" };

/** Set by the fonts loaded for dealer sites (blocks/fonts.ts). */
const FONT_VARIABLE: Record<Theme["font"], string> = {
  hanken: "var(--font-site-hanken)",
  inter: "var(--font-site-inter)",
  poppins: "var(--font-site-poppins)",
  montserrat: "var(--font-site-montserrat)",
  playfair: "var(--font-site-playfair)",
};

/** White or near-black text, whichever contrasts more with the colour. */
export function readableOn(hex: string): string {
  return contrast(hex, WHITE) >= contrast(hex, NEAR_BLACK) ? WHITE : NEAR_BLACK;
}

/**
 * The colour itself if it reads on the background (contrast of at least `minimum`, 4.5 for
 * text), otherwise the nearest shade that does: darker on a light background, lighter on a
 * dark one. A pale yellow brand still gets readable links and eyebrows.
 */
export function textSafe(hex: string, background: string, minimum = 4.5): string {
  if (contrast(hex, background) >= minimum) return hex;
  const toward = luminance(background) > 0.5 ? [0, 0, 0] : [255, 255, 255];
  const [r, g, b] = rgb(hex);
  for (let step = 1; step <= 20; step++) {
    const t = step / 20;
    const mixed = toHex([r + (toward[0] - r) * t, g + (toward[1] - g) * t, b + (toward[2] - b) * t]);
    if (contrast(mixed, background) >= minimum) return mixed;
  }
  return luminance(background) > 0.5 ? NEAR_BLACK : WHITE;
}

/** WCAG contrast ratio between two colours (1 to 21). */
export function contrast(a: string, b: string): number {
  const [light, dark] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (light + 0.05) / (dark + 0.05);
}

/** WCAG relative luminance of a #rrggbb colour. */
export function luminance(hex: string): number {
  const [r, g, b] = rgb(hex).map((value) => {
    const c = value / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function rgb(hex: string): [number, number, number] {
  const value = hex.replace("#", "");
  return [0, 2, 4].map((offset) => parseInt(value.slice(offset, offset + 2), 16)) as [number, number, number];
}

function toHex(channels: number[]): string {
  return `#${channels.map((c) => Math.round(Math.min(255, Math.max(0, c))).toString(16).padStart(2, "0")).join("")}`;
}
