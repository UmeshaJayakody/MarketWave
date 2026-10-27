import { NextResponse, type NextRequest } from "next/server";
import { CUSTOMER_PATHS, SITE_HEADER } from "@/lib/sites/customer-paths";
import { resolveTenant, SITE_BASE_HEADER, siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const API_INTERNAL = process.env.API_INTERNAL_URL ?? process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

/**
 * Multi-tenant routing. Dealer sites are rewritten (not redirected) to the internal
 * /sites/{handle}/... routes, so the visitor keeps seeing the dealer's own URL while one
 * Next.js app renders every site.
 */
export function proxy(request: NextRequest) {
  const { pathname, search } = request.nextUrl;
  const host = request.headers.get("host") ?? "";
  const tenant = resolveTenant(host, pathname, ROOT_DOMAIN);

  // Set (or cleared) here only, so a visitor cannot supply their own value.
  const requestHeaders = new Headers(request.headers);
  requestHeaders.delete(SITE_BASE_HEADER);

  // A dealer's own address calls the API through itself (lib/api/client.ts): passed on to the
  // gateway, naming the site, so its customers' accounts and sign-in cookies are the site's own.
  if (tenant.kind === "site" && tenant.via === "subdomain" && pathname.startsWith("/api/v1/")) {
    requestHeaders.set(SITE_HEADER, tenant.handle);
    return NextResponse.rewrite(new URL(`${pathname}${search}`, API_INTERNAL), { request: { headers: requestHeaders } });
  }

  // The path fallback shares MarketWave's address (and its session): a dealer's customers sign
  // in on the dealer's own address.
  if (tenant.kind === "site" && tenant.via === "path" && CUSTOMER_PATHS.some((path) => tenant.path === path || tenant.path.startsWith(`${path}/`))) {
    return NextResponse.redirect(`${siteUrl(tenant.handle, ROOT_DOMAIN, PROTOCOL)}${tenant.path}${search}`);
  }

  if (tenant.kind === "site") {
    const target = new URL(`/sites/${tenant.handle}${tenant.path === "/" ? "" : tenant.path}${search}`, request.url);
    // Links inside the site: "/stock" on the subdomain, "/s/{handle}/stock" on the path fallback.
    requestHeaders.set(SITE_BASE_HEADER, tenant.via === "path" ? `/s/${tenant.handle}` : "");
    const response = NextResponse.rewrite(target, { request: { headers: requestHeaders } });
    response.headers.set("x-marketwave-site", tenant.handle);
    return response;
  }

  // /sites/* stays reachable directly (a rewritten request passes through here again);
  // dealer pages declare their subdomain URL as canonical, so search engines index that one.
  return NextResponse.next({ request: { headers: requestHeaders } });
}

export const config = {
  matcher: [
    // Everything except Next internals and static files. robots.txt and sitemap.xml go through:
    // each dealer site serves its own.
    "/((?!_next/static|_next/image|vendor/|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|gif|webp|avif|ico|css|js|mjs|map)$).*)",
  ],
};
