import { describe, expect, it } from "vitest";
import { addDays, colomboToday, formatDay, formatDays, isTaken, perDay, rentalDays, TIMES, weekendFrom } from "./format";
import { categoryOf, categorySlug, rentalParamsOf, rentalQuery, rentalQueryOf, rentalsHref } from "./params";

describe("rental formats", () => {
  it("counts days as rental-service does", () => {
    expect(rentalDays("2026-11-07", "2026-11-07")).toBe(1);
    expect(rentalDays("2026-11-07", "2026-11-09")).toBe(2);
    expect(rentalDays("2026-10-31", "2026-11-14")).toBe(14);
  });

  it("moves through days and months", () => {
    expect(addDays("2026-10-30", 3)).toBe("2026-11-02");
    expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
    expect(colomboToday(new Date("2026-10-27T20:00:00Z"))).toBe("2026-10-28");
    // Tuesday: the coming Saturday and Sunday; on a Saturday, that one; on a Sunday, the next.
    expect(weekendFrom("2026-10-27")).toEqual({ from: "2026-10-31", to: "2026-11-01" });
    expect(weekendFrom("2026-10-31")).toEqual({ from: "2026-10-31", to: "2026-11-01" });
    expect(weekendFrom("2026-11-01")).toEqual({ from: "2026-11-07", to: "2026-11-08" });
  });

  it("says days the way people read them", () => {
    expect(formatDay("2026-11-07")).toBe("Sat 7 Nov");
    expect(formatDays("2026-11-07", "2026-11-09")).toBe("Sat 7 Nov to Mon 9 Nov");
    expect(formatDays("2026-11-07", "2026-11-07")).toBe("Sat 7 Nov");
    expect(perDay(8000)).toMatch(/8,000 a day$/);
    expect(TIMES[0]).toEqual([360, "6:00 AM"]);
    expect(TIMES.at(-1)).toEqual([1320, "10:00 PM"]);
  });

  it("knows which days are taken", () => {
    const busy = [{ from: "2026-11-07", to: "2026-11-09" }];
    expect(isTaken("2026-11-07", busy)).toBe(true);
    expect(isTaken("2026-11-09", busy)).toBe(true);
    expect(isTaken("2026-11-10", busy)).toBe(false);
  });
});

describe("rental search parameters", () => {
  it("keeps what the search understands and drops the rest", () => {
    expect(rentalParamsOf({ near: "kandy", category: "three-wheeler", from: "2026-11-07", to: "2026-11-09", driver: "with",
      transmission: "automatic", sort: "price", x: "y" })).toMatchObject({
      near: "kandy", category: "THREE_WHEELER", from: "2026-11-07", to: "2026-11-09", driver: "with", transmission: "AUTOMATIC",
      sort: "price",
    });
    // Days only as a pair, in order.
    expect(rentalParamsOf({ from: "2026-11-09", to: "2026-11-07" })).toMatchObject({ from: undefined, to: undefined });
    expect(rentalParamsOf({ category: "spaceship", driver: "robot" })).toMatchObject({ category: undefined, driver: undefined });
  });

  it("writes addresses back and asks rental-service", () => {
    expect(rentalsHref({})).toBe("/rentals");
    expect(rentalsHref({ category: "THREE_WHEELER", from: "2026-11-07", to: "2026-11-09", page: 1 }))
      .toBe("/rentals?category=three-wheeler&from=2026-11-07&to=2026-11-09");
    expect(categorySlug("THREE_WHEELER")).toBe("three-wheeler");
    expect(categoryOf("suv")).toBe("SUV");
    const query = rentalQueryOf({ driver: "self", page: 2 }, { lat: 7.29, lng: 80.63 });
    expect(query).toMatchObject({ lat: 7.29, radiusKm: 50, driver: "SELF_DRIVE", page: 1, size: 18, sort: "distance" });
    expect(rentalQuery({ category: "VAN", from: "2026-11-07", to: "2026-11-09", q: "" }))
      .toBe("?category=VAN&from=2026-11-07&to=2026-11-09");
  });
});
