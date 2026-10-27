import { describe, expect, it } from "vitest";
import { formatMileage, formatPrice, label, listedFor, timeAgo, whatsappNumber } from "./format";
import { query } from "@/lib/api/query";

describe("formatPrice", () => {
  it("formats rupees without decimals", () => {
    expect(formatPrice(6_750_000, "LKR")).toMatch(/6,750,000/);
    expect(formatPrice(6_750_000, "LKR")).not.toMatch(/\.00/);
  });

  it("formats other currencies with their symbol", () => {
    expect(formatPrice(25_000, "USD")).toBe("$25,000");
  });
});

describe("formatMileage and labels", () => {
  it("adds thousands separators and units", () => {
    expect(formatMileage(62000)).toBe("62,000 km");
    expect(formatMileage(null)).toBeNull();
  });

  it("turns enum values into words", () => {
    expect(label("PLUGIN_HYBRID")).toBe("Plug-in hybrid");
    expect(label(null)).toBeNull();
  });
});

describe("timeAgo", () => {
  const now = Date.parse("2026-06-10T12:00:00Z");

  it.each([
    ["2026-06-10T11:59:30Z", "just now"],
    ["2026-06-10T09:00:00Z", "3 hours ago"],
    ["2026-06-09T12:00:00Z", "yesterday"],
    ["2026-05-20T12:00:00Z", "3 weeks ago"],
  ])("%s -> %s", (iso, expected) => {
    expect(timeAgo(iso, now)).toBe(expected);
  });
});

describe("query", () => {
  it("drops empty values and encodes the rest", () => {
    expect(query({ q: "aqua 2017", brandId: 1, city: "", cursor: null })).toBe("?q=aqua+2017&brandId=1");
    expect(query({})).toBe("");
  });
});

describe("whatsappNumber", () => {
  it("adds the country calling code to local numbers", () => {
    expect(whatsappNumber("077 123 4567", "LK")).toBe("94771234567");
  });

  it("keeps numbers that are already international", () => {
    expect(whatsappNumber("+94 77 123 4567", "LK")).toBe("94771234567");
    expect(whatsappNumber("0044 20 7946 0000", "LK")).toBe("442079460000");
  });

  it("words a price range, or one figure when it rounds to one", () => {
    expect(listedFor(6_650_000, 6_930_000, "LKR")).toMatch(/^Similar ones are listed for Rs\s?6\.65M to Rs\s?6\.93M$/);
    expect(listedFor(6_000_000, 6_000_000, "LKR")).toMatch(/^Similar ones are listed for about Rs\s?6M$/);
  });
});
