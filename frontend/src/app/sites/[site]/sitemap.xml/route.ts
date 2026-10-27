import { getPublishedSite, getSitePosts, getStoreAds } from "@/lib/sites/server";
import { siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

const escape = (text: string) => text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");

/** Each dealer site's own sitemap: its pages, its live ads and its blog posts, at its own address. */
export async function GET(_request: Request, { params }: RouteContext<"/sites/[site]/sitemap.xml">) {
  const { site: handle } = await params;
  const site = await getPublishedSite(handle);
  if (!site?.document) return new Response("Not found", { status: 404 });

  const root = siteUrl(handle, ROOT_DOMAIN, PROTOCOL);
  const [ads, posts] = await Promise.all([getStoreAds(site.store.id, { sort: "newest" }, 60), getSitePosts(handle, 50)]);
  const urls = [
    ...site.document.pages.map((page) => ({ loc: `${root}/${page.slug}`, lastmod: site.publishedAt })),
    ...ads.items.map((ad) => ({ loc: `${root}/vehicles/${ad.slug}`, lastmod: ad.publishedAt })),
    ...posts.map((post) => ({ loc: `${root}/blog/${post.slug}`, lastmod: post.publishedAt })),
  ];
  const body = `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
${urls.map((url) => `  <url><loc>${escape(url.loc)}</loc>${url.lastmod ? `<lastmod>${url.lastmod}</lastmod>` : ""}</url>`).join("\n")}
</urlset>
`;
  return new Response(body, { headers: { "Content-Type": "application/xml; charset=utf-8" } });
}
