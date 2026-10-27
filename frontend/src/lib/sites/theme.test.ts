import { describe, expect, it } from "vitest";
import { contrast, luminance, readableOn, textSafe, themeBackground, themeStyle } from "./theme";

describe("theme", () => {
  it("picks whichever of white or near-black reads better on a colour", () => {
    expect(readableOn("#1d4ed8")).toBe("#ffffff");
    expect(readableOn("#f59e0b")).toBe("#111214");
    // The marketplace's bright orange takes dark text, as its buttons do.
    expect(readableOn("#ff5a1f")).toBe("#111214");
    expect(luminance("#ffffff")).toBeCloseTo(1);
    expect(luminance("#000000")).toBeCloseTo(0);
  });

  it("keeps a colour for text when it reads, and finds a shade that does when it doesn't", () => {
    expect(textSafe("#be3f0c", "#ffffff")).toBe("#be3f0c");
    const yellow = textSafe("#facc15", "#ffffff");
    expect(yellow).not.toBe("#facc15");
    expect(contrast(yellow, "#ffffff")).toBeGreaterThanOrEqual(4.5);
    const indigo = textSafe("#312e81", "#111214");
    expect(contrast(indigo, "#111214")).toBeGreaterThanOrEqual(4.5);
  });

  it("maps a dealer theme onto the design tokens, with the marketplace's neutrals", () => {
    const style = themeStyle({ primary: "#dc2626", accent: "#f97316", mode: "dark", font: "poppins", radius: "none" }) as Record<string, string>;
    expect(style["--primary"]).toBe("#dc2626");
    expect(style["--primary-foreground"]).toBe("#ffffff");
    expect(style["--background"]).toBe("#111214");
    expect(style["--card"]).toBe("#18191c");
    expect(style["--radius"]).toBe("0px");
    expect(style["--font-brand"]).toBe("var(--font-site-poppins)");
    expect(style.colorScheme).toBe("dark");
  });

  it("replaces every marketplace colour, so none of its orange shows on a dealer site", () => {
    const style = themeStyle({ primary: "#1d4ed8", accent: "#0ea5e9", mode: "light", font: "inter", radius: "md" }) as Record<string, string>;
    for (const token of ["--brand", "--chart", "--ring", "--subtle", "--night", "--overlay-shadow", "--primary-text", "--border-strong"]) {
      expect(style[token], token).toBeTruthy();
    }
    expect(style["--brand"]).toBe("#0ea5e9");
    expect(style["--chart"]).toBe("#1d4ed8");
    expect(style["--background"]).toBe("#ffffff");
  });

  it("offers the MarketWave template's font, and the background for the browser bar", () => {
    const style = themeStyle({ primary: "#be3f0c", accent: "#ff5a1f", mode: "light", font: "hanken", radius: "none" }) as Record<string, string>;
    expect(style["--font-brand"]).toBe("var(--font-site-hanken)");
    expect(themeBackground({ primary: "#be3f0c", accent: "#ff5a1f", mode: "dark", font: "hanken", radius: "none" })).toBe("#111214");
  });
});
