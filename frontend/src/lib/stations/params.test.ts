import { describe, expect, it } from "vitest";
import { finderHref, finderParamsOf, searchQuery, stationQueryOf } from "./params";

describe("finder parameters", () => {
  it("keeps what the finder understands and drops the rest", () => {
    expect(finderParamsOf({ near: "kandy", radiusKm: "50", type: "charging", connector: "ccs2", open: "1", sort: "rating", x: "y" }))
      .toEqual({ near: "kandy", radiusKm: 50, type: "CHARGING", connector: "CCS2", open: true, sort: "rating" });
    expect(finderParamsOf({ type: "garage", connector: "plug", radiusKm: "9000", page: "0", near: "<script>" })).toEqual({});
  });

  it("prefers the visitor's own position to a town, and needs both coordinates", () => {
    expect(finderParamsOf({ near: "kandy", lat: "6.9", lng: "79.86" })).toMatchObject({ lat: 6.9, lng: 79.86, near: undefined });
    expect(finderParamsOf({ lat: "6.9" })).toMatchObject({ lat: undefined, lng: undefined });
  });

  it("writes addresses back without empty values", () => {
    expect(finderHref({})).toBe("/stations");
    expect(finderHref({ near: "galle", radiusKm: 25, type: "WASH", offers: true, page: 1 }))
      .toBe("/stations?near=galle&radiusKm=25&type=wash&offers=1");
    // A radius means nothing without a place.
    expect(finderHref({ radiusKm: 25, page: 3 })).toBe("/stations?page=3");
  });

  it("asks station-service for a page of the list, or the map's stations", () => {
    expect(stationQueryOf({ open: true, page: 2 }, { lat: 7.29, lng: 80.63 })).toMatchObject({
      lat: 7.29, lng: 80.63, radiusKm: 25, openNow: true, sort: "distance", page: 1, size: 18,
    });
    expect(stationQueryOf({ view: "map", page: 4 }, null)).toMatchObject({ lat: undefined, radiusKm: undefined, page: 0, size: 50 });
    expect(searchQuery({ lat: 7.29, lng: 80.63, openNow: true, offers: false, q: "" }))
      .toBe("?lat=7.29&lng=80.63&openNow=true");
  });
});
