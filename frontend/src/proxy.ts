import { NextResponse, type NextRequest } from "next/server";
import { resolveTenant, SITE_BASE_HEADER } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";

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
