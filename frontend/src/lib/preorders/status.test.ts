import { describe, expect, it } from "vitest";
import { isFinalMove, isOpen, moveLabel, statusHint } from "./status";

describe("reservation status", () => {
  it("treats a reservation as open until it is declined or cancelled", () => {
    expect(["NEW", "CONTACTED", "ACCEPTED"].every((status) => isOpen(status as never))).toBe(true);
    expect(isOpen("REJECTED")).toBe(false);
    expect(isOpen("CANCELLED")).toBe(false);
  });

  it("asks before moves that close it for good", () => {
    expect(isFinalMove("REJECTED")).toBe(true);
    expect(isFinalMove("CANCELLED")).toBe(true);
    expect(isFinalMove("ACCEPTED")).toBe(false);
  });

  it("names each move and explains where things stand from either side", () => {
    expect(moveLabel("CONTACTED")).toBe("Mark as contacted");
    expect(moveLabel("REJECTED")).toBe("Decline");
    expect(statusHint("ACCEPTED", "BUYER")).toBe("The seller is holding this vehicle for you.");
    expect(statusHint("NEW", "SELLER")).toBe("Call the buyer, then mark it as contacted.");
  });
});
