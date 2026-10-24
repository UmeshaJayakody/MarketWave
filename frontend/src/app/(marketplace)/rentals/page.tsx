import { CarFrontIcon, ChevronLeftIcon, ChevronRightIcon, ListIcon, MapIcon, PlusIcon, UsersRoundIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { RentalFilters, RentalSort } from "@/components/rentals/rental-filters";
import { RentalMap } from "@/components/rentals/rental-map";
import { VehicleCard } from "@/components/rentals/vehicle-card";
import { PendingResults, SearchLink, SearchTransition } from "@/components/search/search-transition";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { Skeleton } from "@/components/ui/skeleton";
import { placeName } from "@/lib/listings/filters";
import { CATEGORY_PLURALS, formatDays } from "@/lib/rentals/format";
import { rentalParamsOf, rentalQueryOf, rentalsHref, type RentalParams, type UrlParams } from "@/lib/rentals/params";
import { searchRentals } from "@/lib/rentals/server";
import { getTown } from "@/lib/stations/server";
import { cn } from "@/lib/utils";

function titleFor(params: RentalParams, town: string | null): string {
  const what = params.category ? CATEGORY_PLURALS[params.category] : "Vehicles";
  const where = params.lat != null ? " near you" : town ? ` near ${town}` : " in Sri Lanka";
  return `${what} for rent${where}`;
}

export async function generateMetadata({ searchParams }: PageProps<"/rentals">): Promise<Metadata> {
  const params = rentalParamsOf(await searchParams);
  const title = titleFor(params, params.near ? placeName(params.near) : null);
  return {
    title,
    description: `${title}: cars, vans and buses from owners and rental businesses, with or without a driver. See free days and prices.`,
    alternates: { canonical: "/rentals" },
    robots: params.lat != null || params.q || params.page || params.from ? { index: false, follow: true } : undefined,
  };
}

export default function RentalsPage(props: PageProps<"/rentals">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-10">
      <Suspense fallback={<SearchSkeleton />}>
        <Rentals searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Rentals({ searchParams }: Pick<PageProps<"/rentals">, "searchParams">) {
  const params = rentalParamsOf((await searchParams) as UrlParams);
  const town = params.near ? await getTown(params.near) : null;
  const point = params.lat != null && params.lng != null ? { lat: params.lat, lng: params.lng }
    : town ? { lat: town.latitude, lng: town.longitude } : null;
  const results = await searchRentals(rentalQueryOf(params, point));
  const title = titleFor(params, town?.name ?? (params.near ? placeName(params.near) : null));
  const view = params.view === "map" ? "map" : "list";
  const page = params.page ?? 1;
  const filtered = Boolean(params.category || params.driver || params.seats || params.transmission || params.maxRate || params.q);

  return (
    <SearchTransition>
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-4 border-b pb-6">
          <div className="flex max-w-2xl flex-col gap-2">
            <p className="eyebrow">Rentals</p>
            <h1 className="title">{title}</h1>
            <p className="text-muted-foreground">
              {params.from && params.to ? <>Free {formatDays(params.from, params.to)}. </> : null}
              Rent from owners and rental businesses, with or without a driver. Ask for your days; the owner confirms.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button asChild variant="ghost"><Link href="/rentals/owners"><UsersRoundIcon /> Rental owners</Link></Button>
            <Button asChild variant="outline"><Link href="/account/rentals"><PlusIcon /> Rent out your vehicle</Link></Button>
          </div>
        </div>

        <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
          <RentalFilters />
          <div className="flex min-w-0 flex-col gap-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-muted-foreground tabular-nums" role="status">
                {results.items.length === 0 ? "No vehicles" : view === "map" ? `${results.items.length}${results.hasMore ? "+" : ""} on the map`
                  : `Page ${page}`}
              </p>
              <div className="flex flex-wrap items-center gap-2">
                <ViewSwitch list={rentalsHref({ ...params, view: undefined })} map={rentalsHref({ ...params, view: "map", page: undefined })} current={view} />
                <RentalSort near={point != null} />
              </div>
            </div>

            <PendingResults className="flex flex-col gap-6">
              {results.items.length === 0 ? (
                <EmptyState icon={<CarFrontIcon />} title={params.from ? "Nothing free on those days" : "No vehicles match"}
                  action={
                    <>
                      {point && (params.radiusKm ?? 50) < 200 && (
                        <Button asChild variant="outline"><SearchLink href={rentalsHref({ ...params, radiusKm: 200, page: undefined })}>Look within 200 km</SearchLink></Button>
                      )}
                      {(filtered || params.from) && (
                        <Button asChild variant="outline">
                          <SearchLink href={rentalsHref({ near: params.near, lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, view: params.view })}>
                            Clear the filters
                          </SearchLink>
                        </Button>
                      )}
                    </>
                  }>
                  Try other days, a wider distance or fewer filters. Own a vehicle? Rent it out here.
                </EmptyState>
              ) : view === "map" ? (
                <RentalMap vehicles={results.items}
                  center={point ? { ...point, label: params.lat != null ? "Your location" : town?.name ?? "Searched town" } : null} />
              ) : (
                <>
                  <ul aria-label="Vehicles" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
                    {results.items.map((vehicle) => <li key={vehicle.id} className="flex"><VehicleCard vehicle={vehicle} /></li>)}
                  </ul>
                  {(page > 1 || results.hasMore) && (
                    <nav aria-label="Pages" className="flex items-center justify-between gap-3 border-t pt-5">
                      {page > 1 ? (
                        <Button asChild variant="outline"><SearchLink href={rentalsHref({ ...params, page: page - 1 })}><ChevronLeftIcon /> Previous</SearchLink></Button>
                      ) : <span />}
                      {results.hasMore && (
                        <Button asChild variant="outline"><SearchLink href={rentalsHref({ ...params, page: page + 1 })}>Next <ChevronRightIcon /></SearchLink></Button>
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
