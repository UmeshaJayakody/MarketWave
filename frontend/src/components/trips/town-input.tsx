"use client";

import { MapPinIcon } from "lucide-react";
import { useEffect, useId, useState } from "react";
import { Input } from "@/components/ui/input";
import { searchApi } from "@/lib/search/api";
import type { City } from "@/lib/search/types";
import { cn } from "@/lib/utils";

export interface Place {
  name: string;
  latitude: number | null;
  longitude: number | null;
}

/**
 * A place on a trip's schedule: any words ("Lunch at Ambepussa"), or a town picked from the
 * suggestions, which brings its point for the trip's distance. Typing again drops the point.
 */
export function TownInput({ value, onChange, label, invalid }: {
  value: Place;
  onChange: (place: Place) => void;
  label: string;
  invalid?: boolean;
}) {
  const id = useId();
  const [cities, setCities] = useState<City[]>([]);
  const [focused, setFocused] = useState(false);
  const text = value.name;

  useEffect(() => {
    if (!focused || text.trim().length < 2 || value.latitude != null) return;
    const controller = new AbortController();
    const timer = setTimeout(() => searchApi.cities(text.trim(), controller.signal).then(setCities).catch(() => undefined), 200);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [text, focused, value.latitude]);

  const pick = (city: City) => {
    setCities([]);
    onChange({ name: city.name, latitude: city.latitude, longitude: city.longitude });
  };

  const open = focused && cities.length > 0 && value.latitude == null;
  return (
    <div className="relative">
      <MapPinIcon aria-hidden className={cn("pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2",
        value.latitude != null ? "text-primary" : "text-muted-foreground")} />
      <Input aria-label={label} value={text} maxLength={120} className="pl-9" placeholder="Town or place" aria-invalid={invalid || undefined}
        role="combobox" aria-expanded={open} aria-controls={`${id}-towns`} autoComplete="off"
        onFocus={() => setFocused(true)} onBlur={() => setFocused(false)}
        onChange={(event) => {
          onChange({ name: event.target.value, latitude: null, longitude: null });
          if (event.target.value.trim().length < 2) setCities([]);
        }}
        onKeyDown={(event) => {
          if (event.key === "Enter") {
            event.preventDefault();
            if (open && cities[0]) pick(cities[0]);
          }
        }} />
      {open && (
        <ul id={`${id}-towns`} role="listbox" aria-label="Towns"
          className="absolute top-full right-0 left-0 z-30 mt-1 max-h-56 overflow-y-auto border bg-popover py-1 shadow-overlay">
          {cities.slice(0, 8).map((city) => (
            <li key={city.slug} role="option" aria-selected={false} onMouseDown={(event) => event.preventDefault()}
              onClick={() => pick(city)} className="cursor-pointer px-3 py-2 text-sm hover:bg-muted">
              {city.name}{city.district && city.district !== city.name && <span className="text-muted-foreground"> · {city.district}</span>}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
