import { describe, expect, it } from "vitest";
import { brandIdOf, fromUrlEnum, resultsTitle, toApiFilters, toUrlEnum } from "./filters";
import type { Taxonomy, VehicleModel } from "./types";

const taxonomy: Taxonomy = {
  categories: [{ id: 2, slug: "suvs", name: "SUVs & Jeeps" }],
  bodyTypes: [{ id: 1, slug: "sedan", name: "Sedan", categoryId: 1 }],
  brands: [{ id: 1, slug: "toyota", name: "Toyota", popular: true }],
  fuelTypes: [{ value: "HYBRID", label: "Hybrid" }, { value: "PLUGIN_HYBRID", label: "Plug-in hybrid" }],
  transmissions: [{ value: "AUTOMATIC", label: "Automatic" }],
  conditions: [{ value: "BRAND_NEW", label: "Brand new" }],
  features: [],
  photoViews: [],
};
const models: VehicleModel[] = [{ id: 1, brandId: 1, categoryId: 1, slug: "aqua", name: "Aqua" }];

describe("toApiFilters", () => {
  it("translates slugs and readable enum values into API IDs and names", () => {
    const filters = toApiFilters(
      { category: "suvs", brand: "toyota", model: "aqua", body: "sedan", fuel: "plugin-hybrid", condition: "brand-new", sort: "price-low" },
      taxonomy,
      models,
    );
    expect(filters).toMatchObject({
      categoryId: 2, brandId: 1, modelId: 1, bodyTypeId: 1, fuelType: "PLUGIN_HYBRID", condition: "BRAND_NEW", sort: "PRICE_LOW",
    });
  });

  it("drops unknown slugs, unknown enum values and malformed numbers", () => {
    const filters = toApiFilters({ brand: "nope", fuel: "steam", priceMin: "-5", yearMin: "20x", mileageMax: "50000" }, taxonomy);
    expect(filters.brandId).toBeUndefined();
    expect(filters.fuelType).toBeUndefined();
    expect(filters.priceMin).toBeUndefined();
    expect(filters.yearMin).toBeUndefined();
    expect(filters.mileageMax).toBe(50000);
  });

  it("ignores a model that belongs to a different brand", () => {
    expect(toApiFilters({ model: "aqua" }, taxonomy, models).modelId).toBeUndefined();
  });

  it("takes the first value of repeated params and trims blanks", () => {
    expect(toApiFilters({ q: ["  aqua ", "prius"], city: "   " }, taxonomy)).toMatchObject({ q: "aqua", city: undefined });
  });
});

describe("helpers", () => {
  it("round-trips enum values through the URL form", () => {
    expect(toUrlEnum("PLUGIN_HYBRID")).toBe("plugin-hybrid");
    expect(fromUrlEnum("plugin-hybrid")).toBe("PLUGIN_HYBRID");
  });

  it("finds the brand to load models for", () => {
    expect(brandIdOf({ brand: "toyota" }, taxonomy)).toBe(1);
    expect(brandIdOf({}, taxonomy)).toBeUndefined();
  });

  it("builds a page title from the filters", () => {
    expect(resultsTitle({ brand: "toyota", model: "aqua", city: "Kandy" }, taxonomy, models)).toBe("Toyota Aqua for sale in Kandy");
    expect(resultsTitle({ category: "suvs" }, taxonomy)).toBe("SUVs & Jeeps for sale");
    expect(resultsTitle({}, taxonomy)).toBe("Vehicles for sale");
  });
});
