import { describe, expect, it } from "vitest";
import { holdsPlace, isActive, progress, statusHint } from "./status";
import { arrivalLabel, originName, placesLabel } from "./format";

describe("pre-order status", () => {
  it("counts active and completed registrations as holding a place", () => {
    expect(holdsPlace("ACTIVE")).toBe(true);
    expect(holdsPlace("COMPLETED")).toBe(true);
    expect(holdsPlace("CANCELLED")).toBe(false);
    expect(isActive("COMPLETED")).toBe(false);
  });

  it("measures progress through the stages", () => {
    expect(progress({ stageIndex: 0, stageCount: 8, status: "ACTIVE" })).toBe(0);
    expect(progress({ stageIndex: 3, stageCount: 7, status: "ACTIVE" })).toBe(50);
    expect(progress({ stageIndex: 7, stageCount: 8, status: "COMPLETED" })).toBe(100);
  });

  it("explains where things stand from either side", () => {
    expect(statusHint({ status: "ACTIVE", stageLabel: "Shipping" }, "BUYER")).toContain("Now: Shipping");
    expect(statusHint({ status: "CANCELLED", stageLabel: "Shipping" }, "SELLER")).toBe("The buyer cancelled this pre-order.");
  });
});

describe("pre-order labels", () => {
  it("names the month and the origin", () => {
    expect(arrivalLabel("2027-03")).toBe("Mar 2027");
    expect(arrivalLabel(null)).toBeNull();
    expect(originName("JP")).toBe("Japan");
    expect(originName("XX")).toBe("XX");
  });

  it("says how many places are left, or why not", () => {
    expect(placesLabel({ places: 10, registered: 7, open: true })).toBe("3 places left");
    expect(placesLabel({ places: 10, registered: 9, open: true })).toBe("1 place left");
    expect(placesLabel({ places: 10, registered: 10, open: true })).toBe("Full");
    expect(placesLabel({ places: 10, registered: 4, open: false })).toBe("Registration closed");
    expect(placesLabel({ places: null, registered: null, open: null })).toBeNull();
  });
});
