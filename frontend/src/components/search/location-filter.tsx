"use client";

import { LocateFixedIcon, MapPinIcon, XIcon } from "lucide-react";
import { useEffect, useId, useState, type KeyboardEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { placeName } from "@/lib/listings/filters";
import { searchApi } from "@/lib/search/api";
import type { City } from "@/lib/search/types";
import { cn } from "@/lib/utils";

const RADII = [5, 10, 25, 50, 100, 200];

export interface LocationChange {
  near?: string;
  lat?: string;
  lng?: string;
  radiusKm?: string;
}

/**
 * Where to search: a city (with suggestions as you type) or the visitor's own position,
 * plus a radius. Reports changes as URL parameters; the parent decides when to navigate.
 */
export function LocationFilter({
  near,
  lat,
  lng,
  radiusKm,
  onChange,
}: {
  near?: string;
  lat?: string;
  lng?: string;
  radiusKm?: string;
  onChange: (change: LocationChange) => void;
}) {
  const id = useId();
  const aroundMe = Boolean(lat && lng);
  const [text, setText] = useState(near ? placeName(near) : "");
  const [cities, setCities] = useState<City[]>([]);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const [locating, setLocating] = useState(false);
  const showing = open && cities.length > 0;

  const choose = (city: City) => {
    setText(city.name);
    setOpen(false);
    setActive(-1);
    onChange({ near: city.slug, radiusKm: radiusKm ?? "25" });
  };

  // The usual combobox keys: arrows move through the suggestions, Enter picks, Escape closes.
  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      setOpen(true);
      if (cities.length === 0) return;
      const step = event.key === "ArrowDown" ? 1 : -1;
      setActive((current) => (current + step + cities.length) % cities.length);
    } else if (event.key === "Enter" && showing && active >= 0) {
      event.preventDefault();
      choose(cities[active]);
    } else if (event.key === "Escape" && showing) {
      event.preventDefault();
      setOpen(false);
      setActive(-1);
    }
  };

  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      searchApi.cities(text.trim(), controller.signal).then(setCities).catch(() => undefined);
    }, 150);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [text, open]);

  const radius = radiusKm ?? "25";

  const locate = () => {
    if (!navigator.geolocation) {
      toast.error("Your browser can't share its location.");
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      (position) => {
        setLocating(false);
        onChange({ lat: position.coords.latitude.toFixed(4), lng: position.coords.longitude.toFixed(4), radiusKm: radius });
      },
      () => {
        setLocating(false);
        toast.error("We couldn't get your location. Pick a city instead.");
      },
      { timeout: 10_000, maximumAge: 300_000 },
    );
  };

  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="caps mb-2 text-muted-foreground">Location</legend>
      {aroundMe ? (
        <div className="flex items-center justify-between gap-2 rounded-md border bg-card px-3 py-2 text-sm">
          <span className="flex items-center gap-2"><LocateFixedIcon className="size-4 text-primary" /> Near your location</span>
          <button type="button" aria-label="Clear location" onClick={() => onChange({})} className="text-muted-foreground hover:text-foreground">
            <XIcon className="size-4" />
          </button>
        </div>
      ) : (
        <div className="relative">
          <Label htmlFor={`${id}-place`} className="sr-only">City</Label>
          <MapPinIcon className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            id={`${id}-place`}
            role="combobox"
            aria-expanded={showing}
            aria-controls={`${id}-cities`}
            aria-autocomplete="list"
            aria-activedescendant={showing && active >= 0 ? `${id}-city-${active}` : undefined}
            autoComplete="off"
            placeholder="Any city"
            value={text}
            onChange={(event) => {
              setText(event.target.value);
              setOpen(true);
              setActive(-1);
              if (!event.target.value && near) onChange({});
            }}
            onKeyDown={onKeyDown}
            onFocus={() => setOpen(true)}
            onBlur={() => {
              setOpen(false);
              setActive(-1);
            }}
            className="pl-9"
          />
          {showing && (
            <ul id={`${id}-cities`} role="listbox" aria-label="Cities"
              className="absolute top-full right-0 left-0 z-30 mt-1 max-h-64 overflow-y-auto rounded-lg border bg-popover py-1 shadow-overlay">
              {cities.map((city, index) => (
                <li
                  key={city.slug}
                  id={`${id}-city-${index}`}
                  role="option"
                  aria-selected={index === active}
                  onMouseDown={(event) => event.preventDefault()}
                  onMouseEnter={() => setActive(index)}
                  onClick={() => choose(city)}
                  className={cn("cursor-pointer px-3 py-2 text-sm", index === active && "bg-muted", city.slug === near && "font-medium text-primary")}
                >
                  {city.name}
                  {city.district && city.district !== city.name && <span className="text-muted-foreground"> · {city.district}</span>}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
      <div className="flex gap-2">
        <NativeSelect
          aria-label="Distance"
          value={radius}
          disabled={!near && !aroundMe}
          onChange={(event) => onChange(aroundMe ? { lat, lng, radiusKm: event.target.value } : { near, radiusKm: event.target.value })}
          className="h-9"
        >
          {RADII.map((km) => <option key={km} value={km}>Within {km} km</option>)}
        </NativeSelect>
        {!aroundMe && (
          <Button type="button" variant="outline" size="icon" className="size-9 shrink-0" onClick={locate} pending={locating}
            aria-label="Use my location" title="Use my location">
            <LocateFixedIcon />
          </Button>
        )}
      </div>
    </fieldset>
  );
}
