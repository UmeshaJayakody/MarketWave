import { describe, expect, it } from "vitest";
import { fromUrlEnum, placeName, resultsTitle, sortsFor, toUrlEnum } from "./filters";

describe("sortsFor", () => {
  it("offers best match only with keywords and nearest only with a location", () => {
    expect(sortsFor({}).options.map((o) => o.value)).not.toContain("relevance");
    expect(sortsFor({}).options.map((o) => o.value)).not.toContain("nearest");
    expect(sortsFor({ q: "aqua" }).options.map((o) => o.value)).toContain("relevance");
    expect(sortsFor({ near: "kandy" }).options.map((o) => o.value)).toContain("nearest");
  });

  it("defaults like the API: best match with keywords, newest otherwise", () => {
    expect(sortsFor({ q: "aqua" }).current).toBe("relevance");
    expect(sortsFor({}).current).toBe("newest");
    expect(sortsFor({ sort: "price-low" }).current).toBe("price-low");
    expect(sortsFor({ sort: "nearest" }).current).toBe("newest");
  });
});

describe("helpers", () => {
  it("round-trips enum values through the URL form", () => {
    expect(toUrlEnum("PLUGIN_HYBRID")).toBe("plugin-hybrid");
    expect(fromUrlEnum("plugin-hybrid")).toBe("PLUGIN_HYBRID");
  });

  it("names places from their slugs", () => {
    expect(placeName("nuwara-eliya")).toBe("Nuwara Eliya");
  });

  it("builds a page title from the search", () => {
    expect(resultsTitle({ brand: "Toyota", model: "Aqua", near: "Kandy" })).toBe("Toyota Aqua for sale near Kandy");
    expect(resultsTitle({ category: "SUVs & Jeeps", city: "Galle" })).toBe("SUVs & Jeeps for sale in Galle");
    expect(resultsTitle({ aroundMe: true })).toBe("Vehicles for sale near you");
    expect(resultsTitle({})).toBe("Vehicles for sale");
  });
});
