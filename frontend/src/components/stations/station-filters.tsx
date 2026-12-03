"use client";

import { SearchIcon, SlidersHorizontalIcon } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { LocationFilter, type LocationChange } from "@/components/search/location-filter";
import { useSearchNavigation } from "@/components/search/search-transition";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { CONNECTORS, CONNECTOR_LABELS, TYPE_LABELS } from "@/lib/stations/format";
import { finderHref, finderParamsOf, type FinderParams, type StationScope } from "@/lib/stations/params";
import type { Connector, StationType } from "@/lib/stations/types";

/**
 * A finder's filters: a sidebar on desktop, a sheet on phones. The URL is the only state. The
 * charging finder filters by connector; the service finder by service or wash.
 */
export function StationFilters({ scope }: { scope: StationScope }) {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState(false);
  const params = finderParamsOf(Object.fromEntries(searchParams));
  const kind = scope === "charging" ? params.connector : params.type;
  const active = [params.near || params.lat, kind, params.open, params.offers, params.q].filter(Boolean).length;
  return (
    <>
      <aside className="hidden lg:block" aria-label="Filters">
        <FilterForm scope={scope} />
      </aside>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetTrigger asChild>
          <Button variant="outline" className="lg:hidden">
            <SlidersHorizontalIcon /> Filters{active > 0 && ` (${active})`}
          </Button>
        </SheetTrigger>
        <SheetContent className="overflow-y-auto">
          <SheetTitle>Filters</SheetTitle>
          <FilterForm scope={scope} onApplied={() => setOpen(false)} />
        </SheetContent>
      </Sheet>
    </>
  );
}

function FilterForm({ scope, onApplied }: { scope: StationScope; onApplied?: () => void }) {
  const searchParams = useSearchParams();
  const { navigate } = useSearchNavigation();
  const id = useId();
  const params = finderParamsOf(Object.fromEntries(searchParams));

  /** Any change starts again from the first page; the view and sort stay. */
  const go = (change: Partial<FinderParams>) => {
    navigate(finderHref(scope, { ...params, ...change, page: undefined }));
    onApplied?.();
  };

  const location = (change: LocationChange) => go({
    near: change.near, radiusKm: change.radiusKm ? Number(change.radiusKm) : undefined,
    lat: change.lat ? Number(change.lat) : undefined, lng: change.lng ? Number(change.lng) : undefined,
  });

  const words = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const q = String(new FormData(event.currentTarget).get("q") ?? "").trim();
    go({ q: q || undefined });
  };

  return (
    <div className="flex flex-col gap-7">
      <form role="search" onSubmit={words} className="flex flex-col gap-2">
        <Label htmlFor={`${id}-q`} className="caps text-muted-foreground">{scope === "charging" ? "Name or town" : "Name or service"}</Label>
        <div className="relative">
          <SearchIcon aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input id={`${id}-q`} name="q" type="search" defaultValue={params.q} key={params.q ?? ""} placeholder={scope === "charging" ? "e.g. fast charge" : "e.g. body wash"} className="pl-9" />
        </div>
      </form>

      <LocationFilter near={params.near} lat={params.lat?.toString()} lng={params.lng?.toString()}
        radiusKm={params.radiusKm?.toString()} onChange={location} />

      {scope === "service" && (
        <fieldset className="flex flex-col gap-2">
          <legend className="caps mb-2 text-muted-foreground">Looking for</legend>
          <ChipGroup label="Service or wash">
            <Chip asChild variant="choice">
              <button type="button" aria-pressed={!params.type} onClick={() => go({ type: undefined })}>Both</button>
            </Chip>
            {SERVICE_TYPES.map((value) => (
              <Chip key={value} asChild variant="choice">
                <button type="button" aria-pressed={params.type === value} onClick={() => go({ type: value })}>{TYPE_LABELS[value]}</button>
              </Chip>
            ))}
          </ChipGroup>
        </fieldset>
      )}

      {scope === "charging" && (
        <div className="flex flex-col gap-2">
          <Label htmlFor={`${id}-connector`} className="caps text-muted-foreground">Connector</Label>
          <NativeSelect id={`${id}-connector`} value={params.connector ?? ""}
            onChange={(event) => go({ connector: (event.target.value || undefined) as Connector | undefined })}>
            <option value="">Any connector</option>
            {CONNECTORS.map((connector) => <option key={connector} value={connector}>{CONNECTOR_LABELS[connector]}</option>)}
          </NativeSelect>
        </div>
      )}

      <fieldset className="flex flex-col gap-3">
        <legend className="caps mb-2 text-muted-foreground">Show only</legend>
        <label className="flex items-center gap-2.5 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={Boolean(params.open)}
            onChange={(event) => go({ open: event.target.checked || undefined })} />
          Open now
        </label>
        <label className="flex items-center gap-2.5 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={Boolean(params.offers)}
            onChange={(event) => go({ offers: event.target.checked || undefined })} />
          With offers
        </label>
      </fieldset>
    </div>
  );
}

const SERVICE_TYPES: StationType[] = ["SERVICE", "WASH"];

/** Nearest first (when there is a place) or best rated first. */
export function StationSort({ scope, near }: { scope: StationScope; near: boolean }) {
  const searchParams = useSearchParams();
  const { navigate } = useSearchNavigation();
  const params = finderParamsOf(Object.fromEntries(searchParams));
  const value = params.sort === "rating" || !near ? "rating" : "distance";
  return (
    <NativeSelect aria-label="Sort" value={value} className="h-9 w-auto"
      onChange={(event) => navigate(finderHref(scope, { ...params, sort: event.target.value === "rating" ? "rating" : undefined, page: undefined }))}>
      {near && <option value="distance">Nearest first</option>}
      <option value="rating">Best rated first</option>
    </NativeSelect>
  );
}
