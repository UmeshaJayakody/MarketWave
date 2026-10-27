/**
 * Decides whether a request is for the marketplace or for a dealer's own website.
 *
 *   marketwave.lk/vehicles            -> marketplace
 *   toyotalanka.marketwave.lk/stock   -> dealer site "toyotalanka", path /stock
 *   marketwave.lk/s/toyotalanka/stock -> same dealer site (path fallback, no wildcard DNS needed)
 *
 * Pure function so it can be unit tested and shared by proxy.ts.
 */

export type Tenant =
  | { kind: "marketplace" }
  | { kind: "site"; handle: string; path: string; via: "subdomain" | "path" };

/**
 * Request header the proxy sets on dealer-site requests: the prefix for links inside the
 * site ("" on the subdomain, "/s/{handle}" on the path fallback).
 */
export const SITE_BASE_HEADER = "x-site-base";

/** Subdomains the platform uses itself; never treated as dealer handles. */
export const RESERVED_SUBDOMAINS = new Set([
  "www", "api", "app", "admin", "auth", "mail", "static", "cdn", "media", "assets",
  "help", "support", "blog", "status", "docs", "dev", "staging", "marketwave",
]);

const HANDLE = /^[a-z][a-z0-9-]{1,38}[a-z0-9]$/;

export function isValidHandle(handle: string): boolean {
  return HANDLE.test(handle) && !handle.includes("--") && !RESERVED_SUBDOMAINS.has(handle);
}

/** Lower-cases and strips the port: "Toyota.Localhost:3000" -> "toyota.localhost". */
function hostname(host: string): string {
  return host.trim().toLowerCase().replace(/:\d+$/, "");
}

export function resolveTenant(host: string, pathname: string, rootDomain: string): Tenant {
  const requestHost = hostname(host);
  const root = hostname(rootDomain);

  if (requestHost !== root && requestHost.endsWith(`.${root}`)) {
    const subdomain = requestHost.slice(0, -(root.length + 1));
    if (!subdomain.includes(".") && isValidHandle(subdomain)) {
      return { kind: "site", handle: subdomain, path: pathname || "/", via: "subdomain" };
    }
  }

  const fallback = /^\/s\/([^/]+)(\/.*)?$/.exec(pathname);
  if (fallback && isValidHandle(fallback[1])) {
    return { kind: "site", handle: fallback[1], path: fallback[2] ?? "/", via: "path" };
  }

  return { kind: "marketplace" };
}

/** Public URL of a dealer site, preferring the subdomain when one is configured. */
export function siteUrl(handle: string, rootDomain: string, protocol = "https"): string {
  return `${protocol}://${handle}.${rootDomain}`;
}
