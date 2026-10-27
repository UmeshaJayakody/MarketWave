import { siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

export async function GET(_request: Request, { params }: RouteContext<"/sites/[site]/robots.txt">) {
  const { site: handle } = await params;
  return new Response(`User-agent: *\nAllow: /\nSitemap: ${siteUrl(handle, ROOT_DOMAIN, PROTOCOL)}/sitemap.xml\n`, {
    headers: { "Content-Type": "text/plain; charset=utf-8" },
  });
}
