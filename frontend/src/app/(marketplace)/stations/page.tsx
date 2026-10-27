import { ChevronLeftIcon, ChevronRightIcon, ListIcon, MapIcon, MapPinnedIcon, PlusIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { StationCard } from "@/components/stations/station-card";
import { StationFilters, StationSort } from "@/components/stations/station-filters";
import { StationMap } from "@/components/stations/station-map";
import { PendingResults, SearchLink, SearchTransition } from "@/components/search/search-transition";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { Skeleton } from "@/components/ui/skeleton";
import { placeName } from "@/lib/listings/filters";
import { CONNECTOR_LABELS, TYPE_PLURALS } from "@/lib/stations/format";
import { finderHref, finderParamsOf, stationQueryOf, type FinderParams, type UrlParams } from "@/lib/stations/params";
import { getTown, searchStations } from "@/lib/stations/server";
import { cn } from "@/lib/utils";

function titleFor(params: FinderParams, town: string | null): string {
  const what = params.connector ? `${CONNECTOR_LABELS[params.connector]} charging stations`
    : params.type ? TYPE_PLURALS[params.type] : "Service, wash and charging stations";
  const where = params.lat != null ? " near you" : town ? ` near ${town}` : " in Sri Lanka";
  return what + where;
}

export async function generateMetadata({ searchParams }: PageProps<"/stations">): Promise<Metadata> {
  const params = finderParamsOf(await searchParams);
  const title = titleFor(params, params.near ? placeName(params.near) : null);
  return {
    title,
    description: `${title}: opening hours, prices, EV chargers, offers and reviews. Book a time online.`,
    alternates: { canonical: "/stations" },
    // Endless combinations of places and filters; the plain finder is the page to index.
    robots: params.lat != null || params.q || params.page ? { index: false, follow: true } : undefined,
  };
}

export default function StationsPage(props: PageProps<"/stations">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-10">
      <Suspense fallback={<FinderSkeleton />}>
        <Finder searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Finder({ searchParams }: Pick<PageProps<"/stations">, "searchParams">) {
  const params = finderParamsOf((await searchParams) as UrlParams);
  const town = params.near ? await getTown(params.near) : null;
  const point = params.lat != null && params.lng != null ? { lat: params.lat, lng: params.lng }
    : town ? { lat: town.latitude, lng: town.longitude } : null;
  const results = await searchStations(stationQueryOf(params, point));
  const title = titleFor(params, town?.name ?? (params.near ? placeName(params.near) : null));
  const view = params.view === "map" ? "map" : "list";
  const page = params.page ?? 1;
  const filtered = Boolean(params.type || params.connector || params.open || params.offers || params.q);

  return (
    <SearchTransition>
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-4 border-b pb-6">
          <div className="flex max-w-2xl flex-col gap-2">
            <p className="eyebrow">Station finder</p>
            <h1 className="title">{title}</h1>
            <p className="text-muted-foreground">
              Garages, wash bays and EV chargers: see what they offer and what it costs, check they&apos;re open, and book a time.
            </p>
          </div>
          <Button asChild variant="outline">
            <Link href="/account/stations/new"><PlusIcon /> List your station</Link>
          </Button>
        </div>

        <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
          <StationFilters />
          <div className="flex min-w-0 flex-col gap-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-muted-foreground tabular-nums" role="status">
                {results.items.length === 0 ? "No stations" : view === "map" ? `${results.items.length}${results.hasMore ? "+" : ""} on the map`
                  : `Page ${page}${point ? " · nearest first" : ""}`}
              </p>
              <div className="flex flex-wrap items-center gap-2">
                <ViewSwitch list={finderHref({ ...params, view: undefined })} map={finderHref({ ...params, view: "map", page: undefined })} current={view} />
                <StationSort near={point != null} />
              </div>
            </div>

            <PendingResults className="flex flex-col gap-6">
              {results.items.length === 0 ? (
                <EmptyState icon={<MapPinnedIcon />} title={point ? "No stations within reach" : "No stations match"}
                  action={
                    <>
                      {point && (params.radiusKm ?? 25) < 200 && (
                        <Button asChild variant="outline">
                          <SearchLink href={finderHref({ ...params, radiusKm: 200, page: undefined })}>Look within 200 km</SearchLink>
                        </Button>
                      )}
                      {filtered && (
                        <Button asChild variant="outline">
                          <SearchLink href={finderHref({ near: params.near, lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, view: params.view })}>
                            Clear the filters
                          </SearchLink>
                        </Button>
                      )}
                    </>
                  }>
                  {point ? "Try a wider distance or fewer filters." : "Try fewer filters, or look near a town."}
                  {" "}Own a station? List it free.
                </EmptyState>
              ) : view === "map" ? (
                <StationMap stations={results.items}
                  center={point ? { ...point, label: params.lat != null ? "Your location" : town?.name ?? "Searched town" } : null} />
              ) : (
                <>
                  <ul aria-label="Stations" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
                    {results.items.map((station) => <li key={station.id} className="flex"><StationCard station={station} /></li>)}
                  </ul>
                  {(page > 1 || results.hasMore) && (
                    <nav aria-label="Pages" className="flex items-center justify-between gap-3 border-t pt-5">
                      {page > 1 ? (
                        <Button asChild variant="outline">
                          <SearchLink href={finderHref({ ...params, page: page - 1 })}><ChevronLeftIcon /> Previous</SearchLink>
                        </Button>
                      ) : <span />}
                      {results.hasMore && (
                        <Button asChild variant="outline">
                          <SearchLink href={finderHref({ ...params, page: page + 1 })}>Next <ChevronRightIcon /></SearchLink>
                        </Button>
                      )}
                    </nav>
                  )}
                </>
              )}
            </PendingResults>
          </div>
        </div>
      </div>
    </SearchTransition>
  );
}

/** List or map: two addresses, switched within the search's transition. */
function ViewSwitch({ list, map, current }: { list: string; map: string; current: "list" | "map" }) {
  return (
    <nav aria-label="View" className="inline-flex w-fit items-center gap-0.5 rounded-lg border bg-subtle p-0.5">
      {([["list", list, ListIcon, "List"], ["map", map, MapIcon, "Map"]] as const).map(([value, href, Icon, label]) => (
        <SearchLink key={value} href={href} aria-current={current === value ? "page" : undefined}
          className={cn("inline-flex h-8 items-center gap-1.5 rounded-md px-3 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground [&_svg]:size-4",
            current === value && "bg-background text-foreground shadow-[0_0_0_1px_var(--border-strong)]")}>
          <Icon /> {label}
        </SearchLink>
      ))}
    </nav>
  );
}

function FinderSkeleton() {
  return (
    <div className="flex flex-col gap-8" aria-busy>
      <div className="flex flex-col gap-3 border-b pb-6">
        <Skeleton className="h-4 w-32" />
        <Skeleton className="h-10 w-96 max-w-full" />
      </div>
      <div className="grid gap-10 lg:grid-cols-[260px_minmax(0,1fr)]">
        <div className="hidden flex-col gap-4 lg:flex">
          {Array.from({ length: 5 }, (_, i) => <Skeleton key={i} className="h-14 w-full" />)}
        </div>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="aspect-[4/3] w-full" />)}
        </div>
      </div>
    </div>
  );
}
