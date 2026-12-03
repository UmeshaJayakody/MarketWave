import { describe, expect, it } from "vitest";
import { differencePhrase, featureName } from "./format";
import { compareHref, parsePair } from "./paths";

describe("comparison addresses", () => {
  it("puts the two slugs either side of -vs-", () => {
    expect(compareHref("toyota-aqua-2017-3f9c1a", "honda-fit-2018-0b7e2d")).toBe("/compare/toyota-aqua-2017-3f9c1a-vs-honda-fit-2018-0b7e2d");
    expect(parsePair("toyota-aqua-2017-3f9c1a-vs-honda-fit-2018-0b7e2d")).toEqual({ left: "toyota-aqua-2017-3f9c1a", right: "honda-fit-2018-0b7e2d" });
  });

  it("splits after the left slug's ID even when a title says vs", () => {
    expect(parsePair("bmw-vs-audi-shootout-car-a1b2c3-vs-audi-a4-2019-d4e5f6"))
      .toEqual({ left: "bmw-vs-audi-shootout-car-a1b2c3", right: "audi-a4-2019-d4e5f6" });
  });

  it("isn't fooled by anything else", () => {
    expect(parsePair("just-one-ad-a1b2c3")).toBeNull();
    expect(parsePair("-vs-x")).toBeNull();
    expect(parsePair("a b-vs-c d")).toBeNull();
  });
});

describe("comparison wording", () => {
  it("names features as the ad page does", () => {
    expect(featureName("reverse_camera")).toBe("Reverse camera");
    expect(featureName("FOUR_WHEEL_DRIVE")).toBe("4WD / AWD");
    expect(featureName("heated_mirrors")).toBe("Heated mirrors");
  });

  it("says a difference as the side that wins it reads", () => {
    expect(differencePhrase({ fact: "year", better: "LEFT", by: 1, unit: null })).toBe("1 year newer");
    expect(differencePhrase({ fact: "mileage", better: "RIGHT", by: 43800, unit: "km" })).toBe("43,800 km fewer on the clock");
    expect(differencePhrase({ fact: "features", better: "LEFT", by: 2, unit: null })).toBe("2 more features");
  });
});
