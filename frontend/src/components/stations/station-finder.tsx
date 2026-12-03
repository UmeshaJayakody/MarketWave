import { ChevronLeftIcon, ChevronRightIcon, ListIcon, MapIcon, MapPinnedIcon } from "lucide-react";
import { StationCard } from "@/components/stations/station-card";
import { StationFilters, StationSort } from "@/components/stations/station-filters";
import { StationMap } from "@/components/stations/station-map";
import { PendingResults, SearchLink, SearchTransition } from "@/components/search/search-transition";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { placeName } from "@/lib/listings/filters";
import { CONNECTOR_LABELS } from "@/lib/stations/format";
import { finderHref, finderParamsOf, stationQueryOf, type FinderParams, type StationScope, type UrlParams } from "@/lib/stations/params";
import { getTown, searchStations } from "@/lib/stations/server";
import { cn } from "@/lib/utils";

/** "CCS2 chargers near Kandy", "Wash stations near you", "Service and wash stations in Sri Lanka". */
export function finderTitle(scope: StationScope, params: FinderParams, town: string | null): string {
  const what = scope === "charging"
    ? params.connector ? `${CONNECTOR_LABELS[params.connector]} chargers` : "EV chargers"
    : params.type === "SERVICE" ? "Service stations" : params.type === "WASH" ? "Wash stations" : "Service and wash stations";
  const where = params.lat != null ? " near you" : town ? ` near ${town}` : " in Sri Lanka";
  return what + where;
}

/** A finder: its filters, then the stations as a list (in pages) or on a map. The address is the only state. */
export async function StationFinder({ scope, searchParams }: { scope: StationScope; searchParams: Promise<UrlParams> }) {
  const params = finderParamsOf(await searchParams);
  const town = params.near ? await getTown(params.near) : null;
  const point = params.lat != null && params.lng != null ? { lat: params.lat, lng: params.lng }
    : town ? { lat: town.latitude, lng: town.longitude } : null;
  const results = await searchStations(stationQueryOf(scope, params, point));
  const title = finderTitle(scope, params, town?.name ?? (params.near ? placeName(params.near) : null));
  const view = params.view === "map" ? "map" : "list";
  const page = params.page ?? 1;
  const filtered = Boolean((scope === "charging" ? params.connector : params.type) || params.open || params.offers || params.q);
  const href = (change: FinderParams) => finderHref(scope, change);
  const noun = scope === "charging" ? "chargers" : "stations";

  return (
    <SearchTransition>
      <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
        <StationFilters scope={scope} />
        <div className="flex min-w-0 flex-col gap-5">
          <div className="flex flex-wrap items-end justify-between gap-3 border-b pb-4">
            <div className="flex flex-col gap-1">
              <h2 id="find-title" className="heading">{title}</h2>
              <p className="text-sm text-muted-foreground tabular-nums" role="status">
                {results.items.length === 0 ? `No ${noun}` : view === "map" ? `${results.items.length}${results.hasMore ? "+" : ""} on the map`
                  : `Page ${page}${point ? " · nearest first" : ""}`}
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <ViewSwitch list={href({ ...params, view: undefined })} map={href({ ...params, view: "map", page: undefined })} current={view} />
              <StationSort scope={scope} near={point != null} />
            </div>
          </div>

          <PendingResults className="flex flex-col gap-6">
            {results.items.length === 0 ? (
              <EmptyState icon={<MapPinnedIcon />} title={point ? `No ${noun} within reach` : `No ${noun} match`}
                action={
                  <>
                    {point && (params.radiusKm ?? 25) < 200 && (
                      <Button asChild variant="outline">
                        <SearchLink href={href({ ...params, radiusKm: 200, page: undefined })}>Look within 200 km</SearchLink>
                      </Button>
                    )}
                    {filtered && (
                      <Button asChild variant="outline">
                        <SearchLink href={href({ near: params.near, lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, view: params.view })}>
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
                        <SearchLink href={href({ ...params, page: page - 1 })}><ChevronLeftIcon /> Previous</SearchLink>
                      </Button>
                    ) : <span />}
                    {results.hasMore && (
                      <Button asChild variant="outline">
                        <SearchLink href={href({ ...params, page: page + 1 })}>Next <ChevronRightIcon /></SearchLink>
                      </Button>
                    )}
                  </nav>
                )}
              </>
            )}
          </PendingResults>
        </div>
      </div>
    </SearchTransition>
  );
}

/** List or map: two addresses, switched within the search's transition. */
function ViewSwitch({ list, map, current }: { list: string; map: string; current: "list" | "map" }) {
  return (
    <nav aria-label="View" className="inline-flex w-fit items-center gap-0.5 rounded-lg border bg-subtle p-0.5">
      {([["list", list, ListIcon, "List"], ["map", map, MapIcon, "Map"]] as const).map(([value, link, Icon, label]) => (
        <SearchLink key={value} href={link} aria-current={current === value ? "page" : undefined}
          className={cn("inline-flex h-8 items-center gap-1.5 rounded-md px-3 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground [&_svg]:size-4",
            current === value && "bg-background text-foreground shadow-[0_0_0_1px_var(--border-strong)]")}>
          <Icon /> {label}
        </SearchLink>
      ))}
    </nav>
  );
}
