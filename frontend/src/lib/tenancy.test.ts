import { describe, expect, it } from "vitest";
import { isValidHandle, resolveTenant } from "./tenancy";

describe("resolveTenant", () => {
  const root = "marketwave.lk";

  it("serves the marketplace on the root domain", () => {
    expect(resolveTenant("marketwave.lk", "/vehicles", root)).toEqual({ kind: "marketplace" });
  });

  it("resolves a dealer subdomain", () => {
    expect(resolveTenant("toyotalanka.marketwave.lk", "/stock", root)).toEqual({
      kind: "site", handle: "toyotalanka", path: "/stock", via: "subdomain",
    });
  });

  it("ignores case and port", () => {
    expect(resolveTenant("ToyotaLanka.localhost:3000", "/", "localhost:3000")).toMatchObject({
      kind: "site", handle: "toyotalanka",
    });
  });

  it("treats reserved subdomains as the marketplace", () => {
    expect(resolveTenant("www.marketwave.lk", "/", root)).toEqual({ kind: "marketplace" });
    expect(resolveTenant("api.marketwave.lk", "/", root)).toEqual({ kind: "marketplace" });
  });

  it("does not treat nested subdomains as dealers", () => {
    expect(resolveTenant("a.b.marketwave.lk", "/", root)).toEqual({ kind: "marketplace" });
  });

  it("does not match look-alike domains", () => {
    expect(resolveTenant("evilmarketwave.lk", "/", root)).toEqual({ kind: "marketplace" });
  });

  it("supports the /s/{handle} path fallback", () => {
    expect(resolveTenant("marketwave.lk", "/s/autohub/about", root)).toEqual({
      kind: "site", handle: "autohub", path: "/about", via: "path",
    });
    expect(resolveTenant("marketwave.lk", "/s/autohub", root)).toMatchObject({ path: "/" });
  });
});

describe("isValidHandle", () => {
  it.each(["toyotalanka", "auto-hub", "abc"])("accepts %s", (handle) => {
    expect(isValidHandle(handle)).toBe(true);
  });

  it.each(["ab", "1cars", "cars-", "my--cars", "admin", "Cars"])("rejects %s", (handle) => {
    expect(isValidHandle(handle)).toBe(false);
  });
});
