import type { Metadata, Viewport } from "next";
import { headers } from "next/headers";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { BLOCKS } from "@/blocks/registry";
import { adsQueryFor, findPage, PageBlocks, SiteShell, stockPathOf } from "@/blocks/site-renderer";
import type { BlockContext } from "@/blocks/types";
import { ComingSoon } from "@/components/sites/coming-soon";
import { DealerAd } from "@/components/sites/dealer-ad";
import { DealerBlogIndex, DealerBlogPost } from "@/components/sites/dealer-blog";
import { Skeleton } from "@/components/ui/skeleton";
import { getAd } from "@/lib/listings/server";
import { featureOn } from "@/lib/sites/customer-paths";
import { searchParamsOf } from "@/lib/search/params";
import { getPublishedSite, getSitePost, getSitePosts, getStoreAds, getStoreFacets } from "@/lib/sites/server";
import { themeBackground } from "@/lib/sites/theme";
import type { SearchHit } from "@/lib/search/types";
import { SITE_BASE_HEADER, siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

// The viewport below depends on which dealer this is, so the page waits for the (cached) site.
export const instant = false;

/** The browser's toolbar takes the site's own background, light or dark. */
export async function generateViewport(props: PageProps<"/sites/[site]/[[...path]]">): Promise<Viewport> {
  const { site: handle } = await props.params;
  const site = await getPublishedSite(handle);
  return site?.document ? { themeColor: themeBackground(site.document.theme) } : {};
}

export async function generateMetadata(props: PageProps<"/sites/[site]/[[...path]]">): Promise<Metadata> {
  const { site: handle, path = [] } = await props.params;
  const site = await getPublishedSite(handle);
  // Before anything streams, so an unknown dealer gets a real 404 status.
  if (!site) notFound();
  const { store, document } = site;
  const canonical = `${siteUrl(handle, ROOT_DOMAIN, PROTOCOL)}/${path.join("/")}`;
  const base: Metadata = {
    // Dealer sites carry their own name, not the marketplace's title template.
    title: { absolute: store.name },
    description: store.tagline ?? undefined,
    alternates: { canonical },
    openGraph: { siteName: store.name, images: store.coverUrl ? [{ url: store.coverUrl }] : undefined },
    icons: store.logoUrl ? { icon: store.logoUrl } : undefined,
  };
  if (!document) return base;

  if (path[0] === "vehicles" && path[1]) {
    const ad = await getAd(path[1]);
    return ad ? { ...base, title: { absolute: `${ad.title} | ${store.name}` } } : base;
  }
  if (path[0] === "blog") {
    const post = path[1] ? await getSitePost(handle, path[1]) : null;
    return { ...base, title: { absolute: post ? `${post.title} | ${store.name}` : `Blog | ${store.name}` }, description: post?.excerpt ?? base.description };
  }
  const page = findPage(document, path[0] ?? "");
  if (!page) return base;
  return {
    ...base,
    title: { absolute: page.seo.title || (page.slug ? `${page.title} | ${store.name}` : store.name) },
    description: page.seo.description || base.description,
  };
}

/**
 * A dealer's website, reached through the rewrite in proxy.ts from {handle}.<root-domain>/...
 * or <root-domain>/s/{handle}/... The site document, the store's ads and its blog are cached
 * reads (tags site:{handle} and ads); publishing in the editor revalidates them.
 */
export default function DealerSitePage(props: PageProps<"/sites/[site]/[[...path]]">) {
  return (
    <Suspense fallback={<SiteSkeleton />}>
      <DealerSite params={props.params} searchParams={props.searchParams} />
    </Suspense>
  );
}

async function DealerSite({ params, searchParams }: Pick<PageProps<"/sites/[site]/[[...path]]">, "params" | "searchParams">) {
  const { site: handle, path = [] } = await params;
  const query = searchParamsOf(await searchParams, ["brand", "sort"]);
  const base = (await headers()).get(SITE_BASE_HEADER) ?? `/sites/${handle}`;

  const site = await getPublishedSite(handle);
  if (!site) notFound();
  const { store, document } = site;
  if (!document) return <ComingSoon store={store} />;

  const shell = (children: React.ReactNode, currentSlug?: string) => (
    <SiteShell document={document} store={store} base={base} currentSlug={currentSlug} account>{children}</SiteShell>
  );

  if (path[0] === "vehicles") {
    if (path.length !== 2) notFound();
    const ad = await getAd(path[1]);
    // Only this store's ads appear under its brand.
    if (!ad || ad.storeId !== store.id) notFound();
    return shell(<DealerAd ad={ad} store={store} base={base} document={document} />);
  }
  if (path[0] === "blog") {
    if (path.length > 2) notFound();
    if (path.length === 1) return shell(<DealerBlogIndex posts={await getSitePosts(handle, 50)} base={base} />);
    const post = await getSitePost(handle, path[1]);
    if (!post) notFound();
    return shell(<DealerBlogPost post={post} base={base} />);
  }
  if (path.length > 1) notFound();
  const page = findPage(document, path[0] ?? "");
  if (!page) notFound();

  const stockBlocks = page.blocks.filter((block) => BLOCKS[block.type]?.usesAds);
  const needsBrands = page.blocks.some((block) => block.type === "BRANDS" || (block.type === "INVENTORY" && block.props.showFilters !== false));
  const needsPosts = page.blocks.some((block) => block.type === "BLOG_POSTS");
  const [ads, facets, posts] = await Promise.all([
    Promise.all(stockBlocks.map(async (block) => {
      const request = adsQueryFor(block, query);
      return [block.id, (await getStoreAds(store.id, request.params, request.limit)).items] as const;
    })),
    needsBrands ? getStoreFacets(store.id) : null,
    needsPosts ? getSitePosts(handle, 12) : [],
  ]);
  const adsByBlock = new Map<string, SearchHit[]>(ads);

  const context: BlockContext = {
    store,
    base,
    stockPath: stockPathOf(document),
    adsFor: (block) => adsByBlock.get(block.id) ?? [],
    brands: facets?.brand ?? [],
    posts,
    params: query,
    editing: false,
    showPrices: featureOn(document, "prices"),
  };
  return shell(<PageBlocks page={page} context={context} />, page.slug);
}

function SiteSkeleton() {
  return (
    <div className="flex flex-1 flex-col gap-4 p-10" aria-busy>
      <Skeleton className="h-12 w-full" />
      <Skeleton className="h-72 w-full" />
      <Skeleton className="h-8 w-1/3" />
    </div>
  );
}
