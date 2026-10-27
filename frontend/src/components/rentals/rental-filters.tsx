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
import { CATEGORIES, CATEGORY_LABELS, weekendFrom } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { rentalParamsOf, rentalsHref, type RentalParams } from "@/lib/rentals/params";
import type { Transmission, VehicleCategory } from "@/lib/rentals/types";

const SEATS = [4, 7, 10, 15, 30, 45];

/** The rentals search's filters: a sidebar on desktop, a sheet on phones. The URL is the only state. */
export function RentalFilters() {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState(false);
  const params = rentalParamsOf(Object.fromEntries(searchParams));
  const active = [params.near || params.lat, params.from, params.category, params.driver, params.seats, params.transmission,
    params.maxRate, params.q].filter(Boolean).length;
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
  const params = rentalParamsOf(Object.fromEntries(searchParams));
  // The earliest pickup day: today in Sri Lanka, known once in the browser.
  const today = useToday() ?? undefined;

  const go = (change: Partial<RentalParams>) => {
    navigate(rentalsHref({ ...params, ...change, page: undefined }));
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

  const dates = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const from = String(data.get("from") ?? "");
    const to = String(data.get("to") ?? "");
    go(from && to && from <= to ? { from, to } : { from: undefined, to: undefined });
  };

  const price = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const value = Number(new FormData(event.currentTarget).get("maxRate"));
    go({ maxRate: value >= 100 ? value : undefined });
  };

  return (
    <div className="flex flex-col gap-7">
      <form role="search" onSubmit={words} className="flex flex-col gap-2">
        <Label htmlFor={`${id}-q`} className="caps text-muted-foreground">Make, model or owner</Label>
        <div className="relative">
          <SearchIcon aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input id={`${id}-q`} name="q" type="search" defaultValue={params.q} key={params.q ?? ""} placeholder="e.g. KDH" className="pl-9" />
        </div>
      </form>

      <form onSubmit={dates} className="flex flex-col gap-2" aria-labelledby={`${id}-dates`}>
        <p id={`${id}-dates`} className="caps text-muted-foreground">Your days</p>
        <div className="grid grid-cols-2 gap-2">
          <div className="flex flex-col gap-1">
            <Label htmlFor={`${id}-from`} className="text-xs">Pick up</Label>
            <Input id={`${id}-from`} name="from" type="date" min={today} defaultValue={params.from} key={`f${params.from}`} className="h-9" />
          </div>
          <div className="flex flex-col gap-1">
            <Label htmlFor={`${id}-to`} className="text-xs">Return</Label>
            <Input id={`${id}-to`} name="to" type="date" min={today} defaultValue={params.to} key={`t${params.to}`} className="h-9" />
          </div>
        </div>
        <div className="flex gap-2">
          <Button type="submit" size="sm" variant="outline">Show free vehicles</Button>
          {params.from && <Button size="sm" variant="ghost" onClick={() => go({ from: undefined, to: undefined })}>Any days</Button>}
        </div>
        {today && !params.from && (
          <Button variant="link" size="sm" className="h-auto w-fit p-0" onClick={() => go(weekendFrom(today))}>
            This weekend
          </Button>
        )}
      </form>

      <LocationFilter near={params.near} lat={params.lat?.toString()} lng={params.lng?.toString()}
        radiusKm={params.radiusKm?.toString()} onChange={location} />

      <fieldset className="flex flex-col gap-2">
        <legend className="caps mb-2 text-muted-foreground">Vehicle</legend>
        <ChipGroup label="Kind of vehicle">
          <Chip asChild variant="choice">
            <button type="button" aria-pressed={!params.category} onClick={() => go({ category: undefined })}>All</button>
          </Chip>
          {CATEGORIES.map((value) => (
            <Chip key={value} asChild variant="choice">
              <button type="button" aria-pressed={params.category === value}
                onClick={() => go({ category: value as VehicleCategory })}>{CATEGORY_LABELS[value]}</button>
            </Chip>
          ))}
        </ChipGroup>
      </fieldset>

      <fieldset className="flex flex-col gap-2">
        <legend className="caps mb-2 text-muted-foreground">Driver</legend>
        <ChipGroup label="Driver">
          {([[undefined, "Either"], ["self", "I'll drive"], ["with", "With a driver"]] as const).map(([value, label]) => (
            <Chip key={label} asChild variant="choice">
              <button type="button" aria-pressed={params.driver === value} onClick={() => go({ driver: value })}>{label}</button>
            </Chip>
          ))}
        </ChipGroup>
      </fieldset>

      <div className="grid grid-cols-2 gap-3">
        <div className="flex flex-col gap-2">
          <Label htmlFor={`${id}-seats`} className="caps text-muted-foreground">Seats</Label>
          <NativeSelect id={`${id}-seats`} value={params.seats ?? ""} className="h-9"
            onChange={(event) => go({ seats: event.target.value ? Number(event.target.value) : undefined })}>
            <option value="">Any</option>
            {SEATS.map((seats) => <option key={seats} value={seats}>{seats}+</option>)}
          </NativeSelect>
        </div>
        <div className="flex flex-col gap-2">
          <Label htmlFor={`${id}-gear`} className="caps text-muted-foreground">Gearbox</Label>
          <NativeSelect id={`${id}-gear`} value={params.transmission ?? ""} className="h-9"
            onChange={(event) => go({ transmission: (event.target.value || undefined) as Transmission | undefined })}>
            <option value="">Any</option>
            <option value="AUTOMATIC">Automatic</option>
            <option value="MANUAL">Manual</option>
          </NativeSelect>
        </div>
      </div>

      <form onSubmit={price} className="flex flex-col gap-2">
        <Label htmlFor={`${id}-max`} className="caps text-muted-foreground">Most a day (Rs)</Label>
        <div className="flex gap-2">
          <Input id={`${id}-max`} name="maxRate" inputMode="numeric" defaultValue={params.maxRate} key={`m${params.maxRate}`}
            placeholder="Any" className="h-9" />
          <Button type="submit" size="sm" variant="outline">Apply</Button>
        </div>
      </form>
    </div>
  );
}

/** Nearest, cheapest or best rated first. */
export function RentalSort({ near }: { near: boolean }) {
  const searchParams = useSearchParams();
  const { navigate } = useSearchNavigation();
  const params = rentalParamsOf(Object.fromEntries(searchParams));
  const value = params.sort ?? (near ? "distance" : "rating");
  return (
    <NativeSelect aria-label="Sort" value={value} className="h-9 w-auto"
      onChange={(event) => navigate(rentalsHref({ ...params, sort: event.target.value === "distance" ? undefined
        : event.target.value as "price" | "rating", page: undefined }))}>
      {near && <option value="distance">Nearest first</option>}
      <option value="price">Cheapest first</option>
      <option value="rating">Best rated first</option>
    </NativeSelect>
  );
}
