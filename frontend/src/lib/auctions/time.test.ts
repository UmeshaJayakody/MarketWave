import { describe, expect, it } from "vitest";
import { timeLeft } from "./time";

describe("timeLeft", () => {
  const now = Date.parse("2026-07-11T08:00:00Z");
  const at = (seconds: number) => new Date(now + seconds * 1000).toISOString();

  it("shows the precision that matters", () => {
    expect(timeLeft(at(2 * 86_400 + 4 * 3_600 + 59), now)).toBe("2d 4h");
    expect(timeLeft(at(3 * 3_600 + 12 * 60 + 5), now)).toBe("3h 12m");
    expect(timeLeft(at(4 * 60 + 10), now)).toBe("4m 10s");
    expect(timeLeft(at(42), now)).toBe("42s");
  });

  it("never goes below zero", () => {
    expect(timeLeft(at(-30), now)).toBe("0s");
  });
});
