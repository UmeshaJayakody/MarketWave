import type { PriceHistory, PriceHistoryMonth } from "./types";

const SHORT = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
const LONG = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];

/** Months since year 0, so that two months' distance is a subtraction. */
export function monthIndex(month: string): number {
  const [year, number] = month.split("-").map(Number);
  return year * 12 + number - 1;
}

/** "Oct 2026", or "October 2026" with {@code long}. */
export function monthName(month: string, long = false): string {
  const [year, number] = month.split("-").map(Number);
  return `${(long ? LONG : SHORT)[number - 1]} ${year}`;
}

export function shortMonth(month: string): string {
  return SHORT[Number(month.split("-")[1]) - 1];
}

/** Percentage change from one price to another. */
export function change(from: number, to: number): number {
  return ((to - from) / from) * 100;
}

/** "−15.6%" or "+3.2%" (a real minus sign). */
export function signedPercent(value: number): string {
  return `${value < 0 ? "−" : "+"}${Math.abs(value).toFixed(1)}%`;
}

export interface HistorySummary {
  first: PriceHistoryMonth;
  latest: PriceHistoryMonth;
  /** From the first month's average to the latest. */
  sinceFirst: number;
  /** The month a year before the latest (or the nearest one after it), when the history reaches that far. */
  yearAgo: PriceHistoryMonth | null;
  sinceYearAgo: number | null;
  /** The ad's price against the latest month's average: negative is below. */
  adVsLatest: number;
}

export function summarize(history: PriceHistory): HistorySummary {
  const { months } = history;
  const first = months[0];
  const latest = months[months.length - 1];
  const target = monthIndex(latest.month) - 12;
  const yearAgo = monthIndex(first.month) <= target ? months.find((month) => monthIndex(month.month) >= target) ?? null : null;
  return {
    first,
    latest,
    sinceFirst: change(first.average, latest.average),
    yearAgo,
    sinceYearAgo: yearAgo ? change(yearAgo.average, latest.average) : null,
    adVsLatest: change(latest.average, history.adPrice),
  };
}

/** The months in runs without gaps: a month with no such ad live breaks the line. */
export function runs(months: PriceHistoryMonth[]): PriceHistoryMonth[][] {
  const result: PriceHistoryMonth[][] = [];
  for (const month of months) {
    const run = result[result.length - 1];
    if (run && monthIndex(month.month) - monthIndex(run[run.length - 1].month) === 1) run.push(month);
    else result.push([month]);
  }
  return result;
}

/** A round step for five to seven gridlines across {@code span}. */
export function niceStep(span: number): number {
  if (span <= 0) return 1;
  const magnitude = 10 ** Math.floor(Math.log10(span / 5));
  for (const factor of [1, 2, 2.5, 5, 10]) {
    if (span / (factor * magnitude) <= 7) return factor * magnitude;
  }
  return 10 * magnitude;
}

/** The range the y axis covers, on whole steps, with every price (and the ad's) inside it. */
export function yDomain(months: PriceHistoryMonth[], adPrice: number): { min: number; max: number; step: number } {
  const low = Math.min(...months.map((month) => month.low), adPrice);
  const high = Math.max(...months.map((month) => month.high), adPrice);
  const step = niceStep(high - low || high * 0.1);
  const min = Math.floor(low / step) * step;
  const max = Math.ceil(high / step) * step;
  return { min, max: max === min ? min + step : max, step };
}

/**
 * Where two direct labels go so they do not overlap: each stays at its point unless the two
 * are closer than {@code gap}, then both move apart around their middle, keeping their order.
 */
export function separate(a: number, b: number, gap: number): [number, number] {
  if (Math.abs(a - b) >= gap) return [a, b];
  const middle = (a + b) / 2;
  return a <= b ? [middle - gap / 2, middle + gap / 2] : [middle + gap / 2, middle - gap / 2];
}
