import { PhoneIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { CSSProperties, ReactNode } from "react";
import { SiteAccount } from "@/components/sites/site-account";
import { Button } from "@/components/ui/button";
import { CustomerSiteProvider, type CustomerSite } from "@/lib/sites/customer";
import { featureOn } from "@/lib/sites/customer-paths";
import { themeStyle } from "@/lib/sites/theme";
import type { Block, Page, PublicStore, SiteDocument } from "@/lib/sites/types";
import { siteUrl } from "@/lib/tenancy";
import { cn } from "@/lib/utils";
import { siteFontVariables } from "./fonts";
import { BLOCKS } from "./registry";
import type { BlockContext } from "./types";

const MARKETPLACE_URL = process.env.NEXT_PUBLIC_MARKETPLACE_URL ?? "http://localhost:3000";
const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

/** What the customer-facing components need to know about the dealer's site. */
export function customerSiteOf(document: SiteDocument, store: PublicStore, base: string): CustomerSite {
  return {
    handle: store.handle,
    name: store.name,
    country: store.country,
    logoUrl: store.logoUrl,
    coverUrl: store.coverUrl,
    stockPath: stockPathOf(document),
    here: base === "",
    url: siteUrl(store.handle, ROOT_DOMAIN, PROTOCOL),
    features: document.features ?? {},
    accounts: document.accounts ?? {},
  };
}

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
  account = false,
}: {
  document: SiteDocument;
  store: PublicStore;
  base: string;
  currentSlug?: string;
  children: ReactNode;
  className?: string;
  style?: CSSProperties;
  /** The live site: its customers sign in from the header. "preview": the editor shows the button, inert. */
  account?: boolean | "preview";
}) {
  const nav = document.pages.filter((page) => page.showInNav);
  const tel = store.phone && featureOn(document, "phone") ? `tel:${store.phone.replace(/[^\d+]/g, "")}` : null;
  const accounts = account && featureOn(document, "accounts");
  return (
    <CustomerSiteProvider site={customerSiteOf(document, store, base)}>
      <div
        // data-mode: the site's own light or dark, whatever the marketplace's theme is.
        data-mode={document.theme.mode}
        style={{ ...themeStyle(document.theme), ...style }}
        className={cn("@container flex min-h-full flex-1 flex-col bg-background font-sans text-foreground", siteFontVariables, className)}
      >
        <header className="sticky top-0 z-30 border-b bg-background/85 backdrop-blur-md">
          <div className="mx-auto flex h-16 max-w-6xl items-center gap-4 px-4 @3xl:px-8">
            <Link href={base || "/"} className="flex min-w-0 items-center gap-2.5 font-bold tracking-tight">
              {store.logoUrl ? (
                <span className="relative size-9 shrink-0 overflow-hidden rounded-md">
                  <Image src={store.logoUrl} alt="" fill unoptimized sizes="36px" className="object-contain" />
                </span>
              ) : (
                <span className="flex size-9 shrink-0 items-center justify-center rounded-md bg-primary text-sm text-primary-foreground">
                  {initials(store.name)}
                </span>
              )}
              <span className="truncate text-lg">{store.name}</span>
            </Link>
            <nav aria-label="Site" className="ml-auto hidden h-full items-stretch gap-6 @3xl:flex">
              {nav.map((page) => (
                <Link key={page.slug} href={pageHref(base, page.slug)} aria-current={page.slug === currentSlug ? "page" : undefined} className={NAV_LINK}>
                  {page.title}
                </Link>
              ))}
            </nav>
            {accounts && (
              <span className="ml-auto flex @3xl:ml-4">
                {account === "preview" ? <Button variant="ghost" size="sm" tabIndex={-1}>Sign in</Button> : <SiteAccount />}
              </span>
            )}
            {tel && (
              <Button asChild size="sm" className={accounts ? "@3xl:ml-1" : "ml-auto @3xl:ml-4"}>
                <a href={tel}>
                  <PhoneIcon /> <span className="hidden @md:inline">{store.phone}</span>
                  <span className="sr-only @md:hidden">Call {store.name}</span>
                </a>
              </Button>
            )}
          </div>
          {/* Phones: the pages as a row that scrolls sideways (no script needed). */}
          <nav aria-label="Site pages" className="flex h-11 gap-5 overflow-x-auto border-t px-4 @3xl:hidden">
            {nav.map((page) => (
              <Link key={page.slug} href={pageHref(base, page.slug)} aria-current={page.slug === currentSlug ? "page" : undefined}
                className={cn(NAV_LINK, "shrink-0")}>
                {page.title}
              </Link>
            ))}
          </nav>
        </header>

        <main className="flex-1">{children}</main>

        <footer className="night hairline-brand">
          <div className="mx-auto grid max-w-6xl gap-8 px-4 py-12 text-sm @3xl:grid-cols-[1.4fr_1fr_1fr] @3xl:px-8">
            <div className="flex flex-col gap-2">
              <p className="text-lg font-bold tracking-tight">{store.name}</p>
              {store.tagline && <p className="text-night-subtle">{store.tagline}</p>}
              {document.footer.text && <p className="text-muted-foreground">{document.footer.text}</p>}
            </div>
            <div className="flex flex-col gap-1.5 text-night-subtle">
              <p className="caps pb-1 text-muted-foreground">Visit or call</p>
              {[store.address, store.city].filter(Boolean).length > 0 && <p>{[store.address, store.city].filter(Boolean).join(", ")}</p>}
              {tel && <a href={tel} className="w-fit hover:text-night-foreground">{store.phone}</a>}
              {store.email && <a href={`mailto:${store.email}`} className="w-fit hover:text-night-foreground">{store.email}</a>}
            </div>
            <div className="flex flex-col gap-1.5 text-night-subtle">
              {Object.values(store.social).some(Boolean) && <p className="caps pb-1 text-muted-foreground">Follow us</p>}
              <ul className="flex flex-wrap gap-x-4 gap-y-1.5">
                {Object.entries(store.social).filter(([, url]) => url).map(([network, url]) => (
                  <li key={network}>
                    <a href={url!} target="_blank" rel="noopener noreferrer" className="capitalize hover:text-night-foreground">{network}</a>
                  </li>
                ))}
              </ul>
            </div>
          </div>
          <div className="border-t">
            <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-2 px-4 py-4 text-xs text-muted-foreground @3xl:px-8">
              <span>&copy; {store.name}</span>
              <a href={MARKETPLACE_URL} className="hover:text-night-foreground">Website by MarketWave</a>
            </div>
          </div>
        </footer>
      </div>
    </CustomerSiteProvider>
  );
}

/** A page link in the header: the current page in full colour, underlined in the dealer's colour. */
const NAV_LINK = cn(
  "relative flex items-center text-sm font-medium text-muted-foreground transition-colors hover:text-foreground",
  "aria-[current=page]:text-foreground after:absolute after:inset-x-0 after:bottom-0 after:h-0.5 after:bg-transparent aria-[current=page]:after:bg-primary",
);

/** "Colombo Prestige Motors" -> "CP", for a store without a logo. */
function initials(name: string): string {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((word) => word[0]!.toUpperCase()).join("");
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
