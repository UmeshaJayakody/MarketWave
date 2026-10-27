import { describe, expect, it } from "vitest";
import { actionsFor, can } from "./status";

describe("ad actions by status", () => {
  it("lets a draft be edited and submitted", () => {
    expect(actionsFor("DRAFT")).toEqual(["edit", "submit", "remove"]);
  });

  it("offers pause and sold only for live ads, reactivate only for paused ones", () => {
    expect(can("ACTIVE", "pause")).toBe(true);
    expect(can("ACTIVE", "reactivate")).toBe(false);
    expect(can("PAUSED", "reactivate")).toBe(true);
    expect(can("DRAFT", "markSold")).toBe(false);
  });

  it("allows nothing on a removed ad", () => {
    expect(actionsFor("REMOVED")).toEqual([]);
  });
});
