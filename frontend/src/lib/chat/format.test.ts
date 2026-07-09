import { describe, expect, it } from "vitest";
import { uuid } from "@/lib/uuid";
import { dayLabel, sameDay } from "./format";

describe("dayLabel", () => {
  const now = new Date(2026, 5, 29, 15, 0);
  const at = (days: number) => new Date(2026, 5, 29 - days, 9, 30).toISOString();

  it("names recent days and dates older ones", () => {
    expect(dayLabel(at(0), now)).toBe("Today");
    expect(dayLabel(at(1), now)).toBe("Yesterday");
    expect(dayLabel(at(3), now)).toMatch(/day$/);
    expect(dayLabel(at(30), now)).toMatch(/2026/);
  });

  it("groups messages by local day", () => {
    expect(sameDay(at(0), new Date(2026, 5, 29, 23, 59).toISOString())).toBe(true);
    expect(sameDay(at(0), at(1))).toBe(false);
  });
});

describe("uuid", () => {
  it("makes v4 UUIDs", () => {
    expect(uuid()).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
  });
});
