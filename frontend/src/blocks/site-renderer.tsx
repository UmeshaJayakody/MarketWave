import { PhoneIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { CSSProperties, ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { themeStyle } from "@/lib/sites/theme";
import type { Block, Page, PublicStore, SiteDocument } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { siteFontVariables } from "./fonts";
import { BLOCKS } from "./registry";
import type { BlockContext } from "./types";

const MARKETPLACE_URL = process.env.NEXT_PUBLIC_MARKETPLACE_URL ?? "http://localhost:3000";

export function pageHref(base: string, slug: string): string {
  return slug ? `${base}/${slug}` : base || "/";
}

/** The page of the site that lists the stock (its first stock-list block), for "see all" links. */
export function stockPathOf(document: SiteDocument): string {
  const page = document.pages.find((p) => p.blocks.some((b) => b.type === "INVENTORY"));
  return page ? `/${page.slug}` : "/";
}

export function findPage(document: SiteDocument, slug: string): Page | undefined {
  return document.pages.find((page) => page.slug === slug);
}

/** What a stock block asks search-service for: its own order and size, plus the page's make filter for stock lists. */
export function adsQueryFor(block: Block, params: Record<string, string>): { params: Record<string, string>; limit: number } {
  const own = typeof block.props.sort === "string" ? block.props.sort : "newest";
  const limit = typeof block.props.limit === "number" ? block.props.limit : 12;
  if (block.type === "INVENTORY") {
    const query: Record<string, string> = { sort: params.sort ?? own };
    if (params.brand) query.brand = params.brand;
    return { params: query, limit };
  }
  return { params: { sort: own }, limit };
}

/** The dealer's site frame: theme, header with the pages, footer with the store's details. */
export function SiteShell({
  document,
  store,
  base,
  currentSlug,
  children,
  className,
  style,
}: {
  document: SiteDocument;
  store: PublicStore;
  base: string;
  currentSlug?: string;
  children: ReactNode;
  className?: string;
  style?: CSSProperties;
}) {
  const nav = document.pages.filter((page) => page.showInNav);
  return (
    <div
      style={{ ...themeStyle(document.theme), ...style }}
      className={cn("@container flex min-h-full flex-col bg-background font-sans text-foreground", siteFontVariables, className)}
    >
      <header className="sticky top-0 z-30 border-b bg-background/90 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center gap-4 px-4 py-3 @3xl:px-8">
          <Link href={base || "/"} className="flex min-w-0 items-center gap-2 font-bold">
            {store.logoUrl ? (
              <span className="relative size-9 shrink-0 overflow-hidden rounded-md">
                <Image src={store.logoUrl} alt="" fill unoptimized sizes="36px" className="object-contain" />
              </span>
            ) : (
              <span className="flex size-9 shrink-0 items-center justify-center rounded-md bg-primary text-primary-foreground">
                {store.name.slice(0, 1)}
              </span>
            )}
            <span className="truncate text-lg">{store.name}</span>
          </Link>
          <nav aria-label="Site" className="ml-auto hidden items-center gap-1 @3xl:flex">
            {nav.map((page) => (
              <Link
                key={page.slug}
                href={pageHref(base, page.slug)}
                aria-current={page.slug === currentSlug ? "page" : undefined}
                className={cn(
                  "rounded-md px-3 py-2 text-sm font-medium transition hover:bg-muted",
                  page.slug === currentSlug && "text-primary",
                )}
              >
                {page.title}
              </Link>
            ))}
          </nav>
          {store.phone && (
            <Button asChild size="sm" className="ml-auto @3xl:ml-2">
              <a href={`tel:${store.phone.replace(/[^\d+]/g, "")}`}>
                <PhoneIcon /> <span className="hidden @md:inline">{store.phone}</span>
              </a>
            </Button>
          )}
        </div>
        {/* Phones: the pages as a scrollable row (no script needed). */}
        <nav aria-label="Site pages" className="flex gap-1 overflow-x-auto border-t px-4 py-2 @3xl:hidden">
          {nav.map((page) => (
            <Link key={page.slug} href={pageHref(base, page.slug)} aria-current={page.slug === currentSlug ? "page" : undefined}
              className={cn("shrink-0 rounded-pill px-3 py-1 text-sm", page.slug === currentSlug ? "bg-primary text-primary-foreground" : "bg-muted")}>
              {page.title}
            </Link>
          ))}
        </nav>
      </header>

      <main className="flex-1">{children}</main>

      <footer className="border-t bg-muted/50">
        <div className="mx-auto grid max-w-6xl gap-6 px-4 py-10 text-sm @3xl:grid-cols-3 @3xl:px-8">
          <div className="flex flex-col gap-1">
            <p className="text-base font-semibold">{store.name}</p>
            {store.tagline && <p className="text-muted-foreground">{store.tagline}</p>}
            {document.footer.text && <p className="text-muted-foreground">{document.footer.text}</p>}
          </div>
          <div className="flex flex-col gap-1 text-muted-foreground">
            {[store.address, store.city].filter(Boolean).length > 0 && <p>{[store.address, store.city].filter(Boolean).join(", ")}</p>}
            {store.phone && <a href={`tel:${store.phone.replace(/[^\d+]/g, "")}`} className="hover:text-foreground">{store.phone}</a>}
            {store.email && <a href={`mailto:${store.email}`} className="hover:text-foreground">{store.email}</a>}
          </div>
          <div className="flex flex-col gap-1 text-muted-foreground @3xl:items-end">
            <ul className="flex flex-wrap gap-3">
              {Object.entries(store.social).filter(([, url]) => url).map(([network, url]) => (
                <li key={network}>
                  <a href={url!} target="_blank" rel="noopener noreferrer" className="capitalize hover:text-foreground">{network}</a>
                </li>
              ))}
            </ul>
            <a href={MARKETPLACE_URL} className="text-xs hover:text-foreground">Website by MarketWave</a>
          </div>
        </div>
      </footer>
    </div>
  );
}

/**
 * The blocks of one page. {@code wrap} lets the editor add selection outlines around each
 * block; the live site renders them as they are.
 */
export function PageBlocks({
  page,
  context,
  wrap,
}: {
  page: Page;
  context: BlockContext;
  wrap?: (block: Block, element: ReactNode, index: number) => ReactNode;
}) {
  return (
    <>
      {page.blocks.map((block, index) => {
        const definition = BLOCKS[block.type];
        if (!definition) return null;
        const element = <definition.Render key={block.id} block={block} context={context} index={index} />;
        return wrap ? wrap(block, element, index) : <div key={block.id} id={`block-${block.id}`}>{element}</div>;
      })}
    </>
  );
}
