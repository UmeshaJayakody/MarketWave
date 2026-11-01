import { describe, expect, it } from "vitest";
import { clockOf, dayNumber, estimateKm, minuteOf, scheduleByDay, tripDays } from "./format";
import { busParamsOf, busQuery, busQueryOf, busesHref } from "./params";

const TRIP = "0199a3b2-7c4d-7e8f-9a0b-1c2d3e4f5a6b";

describe("bus search address", () => {
  it("reads the trip's days, group, amenities and the trip being planned", () => {
    const params = busParamsOf({
      near: "kandy", from: "2026-11-07", to: "2026-11-09", seats: "25", amenities: "air-conditioning,wifi,jacuzzi", sort: "price", trip: TRIP,
    });
    expect(params).toMatchObject({ near: "kandy", from: "2026-11-07", to: "2026-11-09", seats: 25, amenities: ["AIR_CONDITIONING", "WIFI"], sort: "price", trip: TRIP });
  });

  it("drops what doesn't make sense", () => {
    const params = busParamsOf({ from: "2026-11-09", to: "2026-11-07", seats: "200", trip: "not-a-trip", sort: "loudest" });
    expect(params.from).toBeUndefined();
    expect(params.seats).toBeUndefined();
    expect(params.trip).toBeUndefined();
    expect(params.sort).toBeUndefined();
  });

  it("writes the address back, keeping the trip", () => {
    expect(busesHref({ near: "kandy", radiusKm: 150, amenities: ["AIR_CONDITIONING", "USB_CHARGING"], page: 2, trip: TRIP }))
      .toBe(`/trips/buses?near=kandy&radiusKm=150&amenities=air-conditioning%2Cusb-charging&page=2&trip=${TRIP}`);
    expect(busesHref({})).toBe("/trips/buses");
  });

  it("asks rental-service with each amenity repeated and pages from 0", () => {
    const query = busQueryOf(busParamsOf({ amenities: "wifi,tv", page: "3" }), { lat: 7.29, lng: 80.63 });
    expect(query).toMatchObject({ radiusKm: 100, page: 2, sort: "distance" });
    expect(busQuery(query)).toContain("&amenities=WIFI&amenities=TV");
    expect(busQuery({ amenities: ["WIFI"] })).toBe("?amenities=WIFI");
  });
});

describe("trip schedule", () => {
  it("lists every day of the trip and each day's stops", () => {
    expect(tripDays("2026-11-30", "2026-12-02")).toEqual(["2026-11-30", "2026-12-01", "2026-12-02"]);
    const byDay = scheduleByDay("2026-11-07", "2026-11-09", [{ day: "2026-11-07" }, { day: "2026-11-09" }, { day: "2026-11-07" }]);
    expect([...byDay.entries()]).toEqual([["2026-11-07", [0, 2]], ["2026-11-08", []], ["2026-11-09", [1]]]);
    expect(dayNumber("2026-11-07", "2026-11-09")).toBe(3);
  });

  it("turns times into minutes and back", () => {
    expect(minuteOf("08:30")).toBe(510);
    expect(minuteOf("")).toBeNull();
    expect(minuteOf("25:00")).toBeNull();
    expect(clockOf(510)).toBe("08:30");
  });

  it("estimates the road distance as rental-service does: pickup, the stops with a point, and back", () => {
    const colombo = { latitude: 6.9344, longitude: 79.8428 };
    const kandy = { latitude: 7.2906, longitude: 80.6337 };
    const roundTrip = estimateKm(colombo, [kandy, { latitude: null, longitude: null }]);
    // About 95 km each way in a straight line, stretched by the road factor.
    expect(roundTrip).toBeGreaterThan(230);
    expect(roundTrip).toBeLessThan(270);
    expect(estimateKm(null, [kandy])).toBe(0);
    expect(estimateKm(colombo, [])).toBe(0);
  });
});
