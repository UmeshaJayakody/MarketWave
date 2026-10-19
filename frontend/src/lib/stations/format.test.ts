import { describe, expect, it } from "vitest";
import {
  colomboClock, colomboDate, directionsUrl, formatBookingTime, formatClock, formatDay, formatDistance, formatKw,
  formatMinutes, formatServicePrice, formatSlot, openingStatus,
} from "./format";
import type { Hours } from "./types";

/** Tuesday 27 October 2026 at 09:15 in Colombo (UTC+5:30). */
const TUESDAY_MORNING = new Date("2026-10-27T03:45:00Z");

const WEEKDAYS: Hours[] = ["MON", "TUE", "WED", "THU", "FRI"].map((day) => ({ day, opens: "08:00", closes: "17:00" }) as Hours);

describe("station formats", () => {
  it("reads the clock in Sri Lanka time", () => {
    expect(colomboClock(TUESDAY_MORNING)).toEqual({ day: "TUE", time: "09:15" });
    // 20:00 UTC on Tuesday is already Wednesday 01:30 in Colombo.
    expect(colomboClock(new Date("2026-10-27T20:00:00Z"))).toEqual({ day: "WED", time: "01:30" });
  });

  it("says whether a station is open and when that changes", () => {
    expect(openingStatus(WEEKDAYS, TUESDAY_MORNING)).toEqual({ open: true, text: "Open · closes 5:00 PM" });
    expect(openingStatus(WEEKDAYS, new Date("2026-10-27T01:00:00Z"))).toEqual({ open: false, text: "Closed · opens 8:00 AM" });
    // Friday evening: next open on Monday.
    expect(openingStatus(WEEKDAYS, new Date("2026-10-30T13:00:00Z"))).toEqual({ open: false, text: "Closed · opens Monday 8:00 AM" });
    // Tuesday evening: tomorrow.
    expect(openingStatus(WEEKDAYS, new Date("2026-10-27T13:00:00Z"))?.text).toBe("Closed · opens tomorrow 8:00 AM");
    expect(openingStatus([], TUESDAY_MORNING)).toBeNull();
  });

  it("formats distances, power, prices and durations", () => {
    expect(formatDistance(0.04)).toBe("40 m");
    expect(formatDistance(0)).toBe("10 m");
    expect(formatDistance(4.23)).toBe("4.2 km");
    expect(formatDistance(35.4)).toBe("35 km");
    expect(formatKw(60)).toBe("60 kW");
    expect(formatKw(7.4)).toBe("7.4 kW");
    expect(formatServicePrice(null)).toBe("Ask");
    expect(formatServicePrice(12500)).toMatch(/12,500/);
    expect(formatMinutes(45)).toBe("45 min");
    expect(formatMinutes(90)).toBe("1 h 30 min");
    expect(formatMinutes(120)).toBe("2 h");
    expect(formatMinutes(null)).toBeNull();
    expect(formatClock("00:30")).toBe("12:30 AM");
    expect(formatClock("13:05")).toBe("1:05 PM");
  });

  it("shows booking times and dates in Sri Lanka time", () => {
    expect(formatSlot("2026-10-28T04:30:00Z")).toBe("10:00 AM");
    expect(formatBookingTime("2026-10-28T04:30:00Z")).toBe("Wed 28 Oct, 10:00 AM");
    expect(colomboDate(new Date("2026-10-27T20:00:00Z"))).toBe("2026-10-28");
    expect(colomboDate(TUESDAY_MORNING, 2)).toBe("2026-10-29");
    expect(formatDay("2026-10-28")).toBe("Wed 28 Oct");
  });

  it("links directions to the pin", () => {
    expect(directionsUrl(7.2906, 80.6337)).toBe("https://www.google.com/maps/dir/?api=1&destination=7.2906,80.6337");
  });
});
