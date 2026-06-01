import { describe, expect, it } from "vitest";
import { passwordProblems, passwordStrength } from "./password";
import { safeNext } from "./redirect";

describe("passwordProblems", () => {
  it("accepts a reasonable password", () => {
    expect(passwordProblems("Colombo2026", "rajiv@example.com")).toEqual([]);
  });

  it.each([
    ["short1", "Use at least 8 characters"],
    ["onlyletters", "Include at least one letter and one number"],
    ["password123", "This password is too common"],
    ["rajiv2026x", "Do not include your email address"],
  ])("rejects %s", (password, problem) => {
    expect(passwordProblems(password, "rajiv@example.com")).toContain(problem);
  });
});

describe("passwordStrength", () => {
  it("rewards length", () => {
    expect(passwordStrength("abcd1234")).toBeLessThan(passwordStrength("abcd1234abcd1234X!"));
  });

  it("scores common passwords as zero", () => {
    expect(passwordStrength("password123")).toBe(0);
  });
});

describe("safeNext", () => {
  it.each([
    ["/account", "/account"],
    ["/vehicles?q=aqua", "/vehicles?q=aqua"],
    ["//evil.example", "/"],
    ["https://evil.example", "/"],
    ["/\\evil.example", "/"],
    [null, "/"],
  ])("%s -> %s", (input, expected) => {
    expect(safeNext(input)).toBe(expected);
  });
});
