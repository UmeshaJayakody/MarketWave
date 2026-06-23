import { ListIcon, MapIcon, SparklesIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { AdResults } from "@/components/listings/ad-results";
import { SortSelect } from "@/components/listings/sort-select";
import { VehicleFilters } from "@/components/listings/vehicle-filters";
import { ActiveFilters } from "@/components/search/active-filters";
import { ResultsMap } from "@/components/search/results-map";
import { SaveSearchButton } from "@/components/search/save-search-button";
import { SearchBox } from "@/components/search/search-box";
import { Alert } from "@/components/ui/alert";
import { Container } from "@/components/ui/container";
import { Skeleton } from "@/components/ui/skeleton";
import { first, placeName, resultsTitle, type UrlParams } from "@/lib/listings/filters";
import { getTaxonomy } from "@/lib/listings/server";
import type { Taxonomy } from "@/lib/listings/types";
import { FILTER_PARAMS, hasFilters, searchParamsOf } from "@/lib/search/params";
import { getFacets, searchAds } from "@/lib/search/server";
import type { Facets } from "@/lib/search/types";
import { cn } from "@/lib/utils";

function titleFor(params: Record<string, string>, taxonomy: Taxonomy | null, facets: Facets | null): string {
  return resultsTitle({
    brand: taxonomy?.brands.find((b) => b.slug === params.brand)?.name,
    model: facets?.model.find((m) => m.value === params.model)?.label ?? (params.model ? placeName(params.model) : undefined),
    category: taxonomy?.categories.find((c) => c.slug === params.category)?.name,
    city: params.city,
    near: params.near ? placeName(params.near) : undefined,
    aroundMe: Boolean(params.lat),
  });
}

export async function generateMetadata({ searchParams }: PageProps<"/vehicles">): Promise<Metadata> {
  const params = searchParamsOf(await searchParams);
  const [taxonomy, facets] = await Promise.all([getTaxonomy().catch(() => null), params.model ? getFacets(params) : null]);
  const title = titleFor(params, taxonomy, facets);
  return {
    title,
    description: `${title} on MarketWave: compare prices, mileage and photos from sellers and dealers.`,
    // Keyword and location pages are endless variations; let search engines index the browse pages.
    robots: params.q || params.lat ? { index: false, follow: true } : undefined,
  };
}

export default function VehiclesPage(props: PageProps<"/vehicles">) {
  return (
    <Container className="py-6 sm:py-10">
      <Suspense fallback={<ResultsSkeleton />}>
        <Vehicles searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Vehicles({ searchParams }: Pick<PageProps<"/vehicles">, "searchParams">) {
  const raw: UrlParams = await searchParams;
  const params = searchParamsOf(raw);
  const view = first(raw, "view") === "map" ? "map" : "list";
  const [taxonomy, results, exactFacets] = await Promise.all([getTaxonomy(), searchAds(params, view === "map" ? 60 : 24), getFacets(params)]);
  // When keywords only matched by similar spelling, count what is actually shown.
  const facets = results.match === "FUZZY" && params.match !== "fuzzy" ? await getFacets({ ...params, match: "fuzzy" }) : exactFacets;
  const title = titleFor(params, taxonomy, facets);
  const filters = searchParamsOf(params, FILTER_PARAMS);

  const viewHref = (target: "list" | "map") => {
    const next = new URLSearchParams(params);
    if (target === "map") next.set("view", "map");
    return next.size ? `/vehicles?${next}` : "/vehicles";
  };

  return (
    <div className="flex flex-col gap-6">
      <SearchBox key={params.q ?? ""} defaultValue={params.q} current={params} />
      <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
        <VehicleFilters taxonomy={taxonomy} facets={facets} />
        <div className="flex min-w-0 flex-col gap-4">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div>
              <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{title}</h1>
              {facets && (
                <p className="text-sm text-muted-foreground">
                  {facets.total.toLocaleString("en")} {facets.total === 1 ? "vehicle" : "vehicles"}
                </p>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {hasFilters(filters) && <SaveSearchButton filters={filters} suggestedName={title.replace(/ for sale/, "")} />}
              <nav aria-label="View" className="flex rounded-md border p-0.5">
                {(["list", "map"] as const).map((target) => (
                  <Link
                    key={target}
                    href={viewHref(target)}
                    scroll={false}
                    aria-current={view === target ? "page" : undefined}
                    className={cn(
                      "flex items-center gap-1 rounded px-2.5 py-1 text-sm font-medium",
                      view === target ? "bg-primary text-primary-foreground" : "text-muted-foreground hover:text-foreground",
                    )}
                  >
                    {target === "map" ? <MapIcon className="size-4" /> : <ListIcon className="size-4" />}
                    {target === "map" ? "Map" : "List"}
                  </Link>
                ))}
              </nav>
              <SortSelect />
            </div>
          </div>
          <ActiveFilters params={params} taxonomy={taxonomy} facets={facets} />
          {results.match === "FUZZY" && (
            <Alert>
              <span className="flex items-center gap-1.5">
                <SparklesIcon className="size-4" /> No exact matches for “{params.q}”. Showing similar results.
              </span>
            </Alert>
          )}
          {view === "map" ? (
            <ResultsMap hits={results.items} />
          ) : (
            <AdResults key={JSON.stringify(params)} initial={results} params={params} />
          )}
        </div>
      </div>
    </div>
  );
}

function ResultsSkeleton() {
  return (
    <div className="flex flex-col gap-6" aria-busy>
      <Skeleton className="h-10 w-full" />
      <div className="grid gap-10 lg:grid-cols-[260px_minmax(0,1fr)]">
        <div className="hidden flex-col gap-4 lg:flex">
          {Array.from({ length: 8 }, (_, i) => <Skeleton key={i} className="h-14 w-full" />)}
        </div>
        <div className="flex flex-col gap-5">
          <Skeleton className="h-9 w-64" />
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] w-full rounded-xl" />)}
          </div>
        </div>
      </div>
    </div>
  );
}
