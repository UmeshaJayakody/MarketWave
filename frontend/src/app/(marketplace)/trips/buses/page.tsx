import { BusFrontIcon, ChevronLeftIcon, ChevronRightIcon, PlusIcon, RouteIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { PendingResults, SearchLink, SearchTransition } from "@/components/search/search-transition";
import { BusCard } from "@/components/trips/bus-card";
import { BusFilters, BusSort } from "@/components/trips/bus-filters";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { Skeleton } from "@/components/ui/skeleton";
import { placeName } from "@/lib/listings/filters";
import type { UrlParams } from "@/lib/rentals/params";
import { formatDays } from "@/lib/rentals/format";
import { getTown } from "@/lib/stations/server";
import { busParamsOf, busQueryOf, busesHref, type BusParams } from "@/lib/trips/params";
import { searchBuses } from "@/lib/trips/server";

function titleFor(params: BusParams, town: string | null): string {
  const where = params.lat != null ? " near you" : town ? ` near ${town}` : " in Sri Lanka";
  return `Buses for trips${where}`;
}

export async function generateMetadata({ searchParams }: PageProps<"/trips/buses">): Promise<Metadata> {
  const params = busParamsOf(await searchParams);
  const title = titleFor(params, params.near ? placeName(params.near) : null);
  return {
    title,
    description: `${title}: tour and staff buses with their driver and conductor. See each crew's experience, the bus, `
      + "its rates and free days, and ask for a price for your trip.",
    alternates: { canonical: "/trips/buses" },
    robots: params.lat != null || params.q || params.page || params.from || params.trip ? { index: false, follow: true } : undefined,
  };
}

export default function BusesPage(props: PageProps<"/trips/buses">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-10">
      <Suspense fallback={<SearchSkeleton />}>
        <Buses searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Buses({ searchParams }: Pick<PageProps<"/trips/buses">, "searchParams">) {
  const params = busParamsOf((await searchParams) as UrlParams);
  const town = params.near ? await getTown(params.near) : null;
  const point = params.lat != null && params.lng != null ? { lat: params.lat, lng: params.lng }
    : town ? { lat: town.latitude, lng: town.longitude } : null;
  const results = await searchBuses(busQueryOf(params, point));
  const title = titleFor(params, town?.name ?? (params.near ? placeName(params.near) : null));
  const page = params.page ?? 1;
  const filtered = Boolean(params.seats || params.amenities?.length || params.maxPerKm || params.q);

  return (
    <SearchTransition>
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-4 border-b pb-6">
          <div className="flex max-w-2xl flex-col gap-2">
            <p className="eyebrow">Trip planner</p>
            <h1 className="title">{title}</h1>
            <p className="text-muted-foreground">
              {params.from && params.to ? <>Free {formatDays(params.from, params.to)}{params.seats ? `, ${params.seats} seats or more` : ""}. </> : null}
              Every bus comes with its driver and conductor. Ask a few for your trip and confirm the price you like.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button asChild variant="ghost"><Link href="/trips"><RouteIcon /> How it works</Link></Button>
            <Button asChild variant="outline"><Link href="/account/trips/new"><PlusIcon /> Plan a trip</Link></Button>
          </div>
        </div>

        <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
          <BusFilters />
          <div className="flex min-w-0 flex-col gap-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-muted-foreground tabular-nums" role="status">
                {results.items.length === 0 ? "No buses" : `Page ${page}`}
              </p>
              <BusSort near={point != null} />
            </div>

            <PendingResults className="flex flex-col gap-6">
              {results.items.length === 0 ? (
                <EmptyState icon={<BusFrontIcon />} title={params.from ? "No bus free on those days" : "No buses match"}
                  action={
                    <>
                      {point && (params.radiusKm ?? 100) < 300 && (
                        <Button asChild variant="outline"><SearchLink href={busesHref({ ...params, radiusKm: 300, page: undefined })}>Look within 300 km</SearchLink></Button>
                      )}
                      {(filtered || params.from) && (
                        <Button asChild variant="outline">
                          <SearchLink href={busesHref({ near: params.near, lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, trip: params.trip })}>
                            Clear the filters
                          </SearchLink>
                        </Button>
                      )}
                    </>
                  }>
                  Try other days, a wider distance or fewer filters. Operators base their buses all over the island.
                </EmptyState>
              ) : (
                <>
                  <ul aria-label="Buses" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
                    {results.items.map((bus) => <li key={bus.id} className="flex"><BusCard bus={bus} trip={params.trip} /></li>)}
                  </ul>
                  {(page > 1 || results.hasMore) && (
                    <nav aria-label="Pages" className="flex items-center justify-between gap-3 border-t pt-5">
                      {page > 1 ? (
                        <Button asChild variant="outline"><SearchLink href={busesHref({ ...params, page: page - 1 })}><ChevronLeftIcon /> Previous</SearchLink></Button>
                      ) : <span />}
                      {results.hasMore && (
                        <Button asChild variant="outline"><SearchLink href={busesHref({ ...params, page: page + 1 })}>Next <ChevronRightIcon /></SearchLink></Button>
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

function SearchSkeleton() {
  return (
    <div className="flex flex-col gap-8" aria-busy>
      <div className="flex flex-col gap-3 border-b pb-6">
        <Skeleton className="h-4 w-32" />
        <Skeleton className="h-10 w-96 max-w-full" />
      </div>
      <div className="grid gap-10 lg:grid-cols-[260px_minmax(0,1fr)]">
        <div className="hidden flex-col gap-4 lg:flex">{Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-14 w-full" />)}</div>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="aspect-[4/3] w-full" />)}
        </div>
      </div>
    </div>
  );
}
