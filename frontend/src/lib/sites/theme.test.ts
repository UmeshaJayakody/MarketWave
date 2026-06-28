import { describe, expect, it } from "vitest";
import { luminance, readableOn, themeStyle } from "./theme";

describe("theme", () => {
  it("picks readable text for a colour", () => {
    expect(readableOn("#1d4ed8")).toBe("#ffffff");
    expect(readableOn("#f59e0b")).toBe("#0f172a");
    expect(luminance("#ffffff")).toBeCloseTo(1);
    expect(luminance("#000000")).toBeCloseTo(0);
  });

  it("maps a dealer theme onto the design tokens", () => {
    const style = themeStyle({ primary: "#dc2626", accent: "#f97316", mode: "dark", font: "poppins", radius: "none" }) as Record<string, string>;
    expect(style["--primary"]).toBe("#dc2626");
    expect(style["--primary-foreground"]).toBe("#ffffff");
    expect(style["--background"]).toBe("#0b0f17");
    expect(style["--radius"]).toBe("0px");
    expect(style["--font-geist-sans"]).toBe("var(--font-site-poppins)");
    expect(style.colorScheme).toBe("dark");
  });
});
