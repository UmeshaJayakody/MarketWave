import { describe, expect, it } from "vitest";
import { monthName, niceStep, runs, separate, signedPercent, summarize, yDomain } from "./price-history";
import type { PriceHistory, PriceHistoryMonth } from "./types";

const month = (key: string, average: number, ads = 3): PriceHistoryMonth => ({
  month: key, average, low: average * 0.95, high: average * 1.05, ads,
});

const history = (months: PriceHistoryMonth[], adPrice: number): PriceHistory => ({
  adId: "ad", vehicle: "2023 Genesis GV70", brandName: "Genesis", modelName: "GV70", year: 2023, fuelType: "HYBRID",
  transmission: "AUTOMATIC", currency: "LKR", adPrice, adLive: true, months,
});

describe("price history", () => {
  it("sums up the change since the first month, over the last year, and for this ad", () => {
    const months = [month("2024-03", 52_000_000), month("2025-10", 46_000_000), month("2026-10", 44_000_000)];

    const summary = summarize(history(months, 41_800_000));

    expect(summary.first.month).toBe("2024-03");
    expect(summary.sinceFirst).toBeCloseTo(-15.38, 2);
    expect(summary.yearAgo?.month).toBe("2025-10");
    expect(summary.sinceYearAgo).toBeCloseTo(-4.35, 2);
    expect(summary.adVsLatest).toBeCloseTo(-5, 5);
  });

  it("has no year-on-year figure while the history is younger than a year", () => {
    const summary = summarize(history([month("2026-06", 7_000_000), month("2026-10", 6_800_000)], 6_800_000));

    expect(summary.yearAgo).toBeNull();
    expect(summary.sinceYearAgo).toBeNull();
  });

  it("uses the nearest later month when the month a year back had no ads", () => {
    const months = [month("2025-08", 9_000_000), month("2025-11", 8_800_000), month("2026-10", 8_000_000)];

    expect(summarize(history(months, 8_000_000)).yearAgo?.month).toBe("2025-11");
  });

  it("breaks the line where a month had no ads", () => {
    const months = [month("2025-11", 1), month("2025-12", 1), month("2026-01", 1), month("2026-03", 1)];

    expect(runs(months).map((run) => run.map((m) => m.month))).toEqual([["2025-11", "2025-12", "2026-01"], ["2026-03"]]);
  });

  it("steps the axis in round amounts and keeps the ad inside it", () => {
    expect(niceStep(16_000_000)).toBe(2_500_000);
    expect(niceStep(900_000)).toBe(200_000);

    const domain = yDomain([month("2026-09", 45_000_000), month("2026-10", 44_000_000)], 40_000_000);
    expect(domain.min).toBeLessThanOrEqual(40_000_000);
    expect(domain.max).toBeGreaterThanOrEqual(45_000_000 * 1.05);
    expect(domain.min % domain.step).toBe(0);
  });

  it("moves direct labels apart only when they would overlap", () => {
    expect(separate(100, 200, 34)).toEqual([100, 200]);
    expect(separate(100, 110, 34)).toEqual([88, 122]);
    expect(separate(110, 100, 34)).toEqual([122, 88]);
  });

  it("names months and signs changes", () => {
    expect(monthName("2026-10")).toBe("Oct 2026");
    expect(monthName("2026-10", true)).toBe("October 2026");
    expect(signedPercent(-15.62)).toBe("−15.6%");
    expect(signedPercent(3.21)).toBe("+3.2%");
  });
});
