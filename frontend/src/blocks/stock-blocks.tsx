import { CarFrontIcon } from "lucide-react";
import Link from "next/link";
import { AdCard } from "@/components/listings/ad-card";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { toAdCard } from "@/lib/search/params";
import type { SearchHit } from "@/lib/search/types";
import { Section } from "./section";
import { bool, siteHref, str, type BlockContext, type BlockRenderProps } from "./types";

const SORT_LABELS: Record<string, string> = {
  newest: "Newest",
  "price-low": "Lowest price",
  "price-high": "Highest price",
  "year-newest": "Newest models",
};

function AdGrid({ ads, context }: { ads: SearchHit[]; context: BlockContext }) {
  if (ads.length === 0) {
    return (
      <div className="flex flex-col items-center gap-2 rounded-xl border border-dashed border-border-strong py-12 text-center text-muted-foreground">
        <CarFrontIcon className="size-8" />
        <p>{context.editing ? "Your live ads will appear here." : "New stock is on its way. Call us to hear what is arriving."}</p>
      </div>
    );
  }
  return (
    <ul className="grid grid-cols-1 gap-4 @xl:grid-cols-2 @4xl:grid-cols-3">
      {ads.map((hit) => (
        <li key={hit.id}>
          <AdCard ad={toAdCard(hit)} href={`${context.base}/vehicles/${hit.slug}`} likeable={false} comparable={false} showPrice={context.showPrices}
            className="h-full" />
        </li>
      ))}
    </ul>
  );
}

/** The store's stock, with make and sort filters as plain links (crawlable, no script needed). */
export function InventoryBlock({ block, context }: BlockRenderProps) {
  const ads = context.adsFor(block);
  const showFilters = bool(block.props, "showFilters", true);
  const brand = context.params.brand;
  const sort = context.params.sort ?? str(block.props, "sort", "newest");
  const here = (change: Record<string, string | undefined>) => {
    const next = new URLSearchParams({ ...context.params, ...change } as Record<string, string>);
    for (const [key, value] of [...next.entries()]) if (!value) next.delete(key);
    return `?${next}`;
  };

  return (
    <Section eyebrow={str(block.props, "eyebrow")} heading={str(block.props, "heading")}>
      {showFilters && (
        <div className="flex flex-col gap-3 border-y py-4 @3xl:flex-row @3xl:items-center @3xl:justify-between">
          <nav aria-label="Filter by make">
            <ChipGroup>
              <FilterChip href={here({ brand: undefined })} active={!brand}>All makes</FilterChip>
              {context.brands.map((entry) => (
                <FilterChip key={entry.value} href={here({ brand: entry.value })} active={brand === entry.value}>
                  {entry.label} <span className="text-muted-foreground tabular-nums">{entry.count}</span>
                </FilterChip>
              ))}
            </ChipGroup>
          </nav>
          <nav aria-label="Sort" className="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
            {Object.entries(SORT_LABELS).map(([value, text]) => (
              <Link key={value} href={here({ sort: value })} scroll={false} aria-current={sort === value ? "true" : undefined}
                className="text-muted-foreground transition-colors hover:text-foreground aria-[current]:font-semibold aria-[current]:text-foreground">
                {text}
              </Link>
            ))}
          </nav>
        </div>
      )}
      <AdGrid ads={ads} context={context} />
    </Section>
  );
}

function FilterChip({ href, active, children }: { href: string; active: boolean; children: React.ReactNode }) {
  return (
    <Chip variant="choice" asChild>
      <Link href={href} scroll={false} aria-current={active ? "page" : undefined}>{children}</Link>
    </Chip>
  );
}

export function FeaturedBlock({ block, context }: BlockRenderProps) {
  const ads = context.adsFor(block);
  const linkLabel = str(block.props, "linkLabel");
  return (
    <Section eyebrow={str(block.props, "eyebrow")} heading={str(block.props, "heading")} subheading={str(block.props, "subheading")}>
      <AdGrid ads={ads} context={context} />
      {linkLabel && ads.length > 0 && (
        <Button asChild variant="outline" className="self-center">
          <Link href={siteHref(context.base, str(block.props, "link") || context.stockPath)}>{linkLabel}</Link>
        </Button>
      )}
    </Section>
  );
}

export function BrandsBlock({ block, context }: BlockRenderProps) {
  if (context.brands.length === 0 && !context.editing) return null;
  return (
    <Section heading={str(block.props, "heading")} subheading={str(block.props, "text")}>
      {context.brands.length === 0 ? (
        <p className="text-muted-foreground">The makes in your stock will appear here.</p>
      ) : (
        <ul className="flex flex-wrap gap-2">
          {context.brands.map((entry) => (
            <li key={entry.value}>
              <Chip variant="choice" asChild className="h-10 px-4 text-sm">
                <Link href={`${siteHref(context.base, context.stockPath)}?brand=${entry.value}`}>
                  {entry.label}
                  <span className="text-muted-foreground tabular-nums">{entry.count}</span>
                </Link>
              </Chip>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}
