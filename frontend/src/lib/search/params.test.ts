import { describe, expect, it } from "vitest";
import { describeQuery, hasFilters, searchParamsOf, toAdCard } from "./params";
import type { SearchHit } from "./types";

describe("searchParamsOf", () => {
  it("keeps the search parameters, first values only, trimmed", () => {
    expect(searchParamsOf({ brand: ["toyota", "honda"], q: " aqua ", view: "map", cursor: "x", sort: "price-low", city: "" }))
      .toEqual({ brand: "toyota", q: "aqua", sort: "price-low" });
  });

  it("reads URLSearchParams too", () => {
    expect(searchParamsOf(new URLSearchParams("near=kandy&radiusKm=25&match=fuzzy"))).toEqual({
      near: "kandy",
      radiusKm: "25",
      match: "fuzzy",
    });
  });
});

describe("hasFilters", () => {
  it("ignores sorting", () => {
    expect(hasFilters({ sort: "newest" })).toBe(false);
    expect(hasFilters({ near: "kandy" })).toBe(true);
  });
});

describe("toAdCard", () => {
  it("maps a hit to the shared card shape", () => {
    const hit = {
      id: "1", slug: "aqua", title: "Aqua", price: 6750000, currency: "LKR", negotiable: true, brand: "Toyota", model: "Aqua",
      manufactureYear: 2017, mileageKm: 62000, fuelType: "HYBRID", transmission: "AUTOMATIC", condition: "USED", city: "Kandy",
      country: "LK", latitude: 7.29, longitude: 80.63, coverImageUrl: null, photoCount: 3, storeId: null,
      publishedAt: "2026-06-16T08:00:00Z", distanceKm: 2.4, availability: "IN_STOCK", preOrder: null,
    } satisfies SearchHit;
    expect(toAdCard(hit)).toMatchObject({ status: "ACTIVE", likeCount: 0, likedByMe: null, distanceKm: 2.4, fuelType: "HYBRID" });
  });
});

describe("describeQuery", () => {
  it("reads a saved query string as words", () => {
    expect(describeQuery("q=g%20grade&brand=toyota&model=aqua&fuel=plugin-hybrid&priceMax=7000000&near=kandy&radiusKm=10"))
      .toBe("“g grade” · Toyota Aqua · Plugin Hybrid · Under 7M · Within 10 km of Kandy");
    expect(describeQuery("")).toBe("All vehicles");
  });
});
