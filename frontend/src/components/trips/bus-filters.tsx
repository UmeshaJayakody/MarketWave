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
import { useToday } from "@/lib/rentals/hooks";
import { AMENITY_FILTERS, AMENITY_LABELS } from "@/lib/trips/format";
import { busParamsOf, busesHref, type BusParams } from "@/lib/trips/params";
import type { Amenity } from "@/lib/trips/types";

/** The bus search's filters: a sidebar on desktop, a sheet on phones. The URL is the only state. */
export function BusFilters() {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState(false);
  const params = busParamsOf(Object.fromEntries(searchParams));
  const active = [params.near || params.lat, params.from, params.seats, params.amenities?.length, params.maxPerKm, params.q]
    .filter(Boolean).length;
  return (
    <>
      <aside className="hidden lg:block" aria-label="Filters"><FilterForm /></aside>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetTrigger asChild>
          <Button variant="outline" className="lg:hidden"><SlidersHorizontalIcon /> Filters{active > 0 && ` (${active})`}</Button>
        </SheetTrigger>
        <SheetContent className="overflow-y-auto">
          <SheetTitle>Filters</SheetTitle>
          <FilterForm onApplied={() => setOpen(false)} />
        </SheetContent>
      </Sheet>
    </>
  );
}

function FilterForm({ onApplied }: { onApplied?: () => void }) {
  const searchParams = useSearchParams();
  const { navigate } = useSearchNavigation();
  const id = useId();
  const params = busParamsOf(Object.fromEntries(searchParams));
  const today = useToday() ?? undefined;

  const go = (change: Partial<BusParams>) => {
    navigate(busesHref({ ...params, ...change, page: undefined }));
    onApplied?.();
  };

  const location = (change: LocationChange) => go({
    near: change.near, radiusKm: change.radiusKm ? Number(change.radiusKm) : undefined,
    lat: change.lat ? Number(change.lat) : undefined, lng: change.lng ? Number(change.lng) : undefined,
  });

  const words = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    go({ q: String(new FormData(event.currentTarget).get("q") ?? "").trim() || undefined });
  };

  const trip = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const from = String(data.get("from") ?? "");
    const to = String(data.get("to") ?? "") || from;
    const seats = Number(data.get("seats"));
    go({
      ...(from && to && from <= to ? { from, to } : { from: undefined, to: undefined }),
      seats: seats >= 1 && seats <= 80 ? seats : undefined,
    });
  };

  const toggle = (amenity: Amenity) => {
    const current = params.amenities ?? [];
    const next = current.includes(amenity) ? current.filter((a) => a !== amenity) : [...current, amenity];
    go({ amenities: next.length ? next : undefined });
  };

  const price = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const value = Number(new FormData(event.currentTarget).get("maxPerKm"));
    go({ maxPerKm: value >= 1 ? value : undefined });
  };

  return (
    <div className="flex flex-col gap-7">
      <form role="search" onSubmit={words} className="flex flex-col gap-2">
        <Label htmlFor={`${id}-q`} className="caps text-muted-foreground">Bus or operator</Label>
        <div className="relative">
          <SearchIcon aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input id={`${id}-q`} name="q" type="search" defaultValue={params.q} key={params.q ?? ""} placeholder="e.g. Rosa" className="pl-9" />
        </div>
      </form>

      <form onSubmit={trip} className="flex flex-col gap-2" aria-labelledby={`${id}-trip`}>
        <p id={`${id}-trip`} className="caps text-muted-foreground">Your trip</p>
        <div className="grid grid-cols-2 gap-2">
          <div className="flex flex-col gap-1">
            <Label htmlFor={`${id}-from`} className="text-xs">First day</Label>
            <Input id={`${id}-from`} name="from" type="date" min={today} defaultValue={params.from} key={`f${params.from}`} className="h-9" />
          </div>
          <div className="flex flex-col gap-1">
            <Label htmlFor={`${id}-to`} className="text-xs">Last day</Label>
            <Input id={`${id}-to`} name="to" type="date" min={today} defaultValue={params.to} key={`t${params.to}`} className="h-9" />
          </div>
        </div>
        <div className="flex flex-col gap-1">
          <Label htmlFor={`${id}-seats`} className="text-xs">People going</Label>
          <Input id={`${id}-seats`} name="seats" type="number" min={1} max={80} defaultValue={params.seats} key={`s${params.seats}`}
            className="h-9" placeholder="Any" />
        </div>
        <div className="flex gap-2">
          <Button type="submit" size="sm" variant="outline">Show free buses</Button>
          {(params.from || params.seats) && (
            <Button size="sm" variant="ghost" onClick={() => go({ from: undefined, to: undefined, seats: undefined })}>Any</Button>
          )}
        </div>
      </form>

      <LocationFilter near={params.near} lat={params.lat?.toString()} lng={params.lng?.toString()}
        radiusKm={params.radiusKm?.toString()} onChange={location} />

      <fieldset className="flex flex-col gap-2">
        <legend className="caps mb-2 text-muted-foreground">On board</legend>
        <ChipGroup label="On board">
          {AMENITY_FILTERS.map((amenity) => (
            <Chip key={amenity} asChild variant="choice">
              <button type="button" aria-pressed={params.amenities?.includes(amenity) ?? false} onClick={() => toggle(amenity)}>
                {AMENITY_LABELS[amenity]}
              </button>
            </Chip>
          ))}
        </ChipGroup>
      </fieldset>

      <form onSubmit={price} className="flex flex-col gap-2">
        <Label htmlFor={`${id}-max`} className="caps text-muted-foreground">Most a km (Rs)</Label>
        <div className="flex gap-2">
          <Input id={`${id}-max`} name="maxPerKm" inputMode="numeric" defaultValue={params.maxPerKm} key={`m${params.maxPerKm}`}
            placeholder="Any" className="h-9" />
          <Button type="submit" size="sm" variant="outline">Apply</Button>
        </div>
      </form>
    </div>
  );
}

/** Nearest, cheapest, best rated or biggest first. */
export function BusSort({ near }: { near: boolean }) {
  const searchParams = useSearchParams();
  const { navigate } = useSearchNavigation();
  const params = busParamsOf(Object.fromEntries(searchParams));
  const value = params.sort ?? (near ? "distance" : "rating");
  return (
    <NativeSelect aria-label="Sort" value={value} className="h-9 w-auto"
      onChange={(event) => navigate(busesHref({ ...params, sort: event.target.value === "distance" ? undefined
        : event.target.value as "price" | "rating" | "seats", page: undefined }))}>
      {near && <option value="distance">Nearest first</option>}
      <option value="price">Cheapest a km first</option>
      <option value="rating">Best rated first</option>
      <option value="seats">Most seats first</option>
    </NativeSelect>
  );
}
