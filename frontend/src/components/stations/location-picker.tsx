"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { LocateFixedIcon, MapPinIcon } from "lucide-react";
import type { Map as MapLibreMap, Marker as MapLibreMarker } from "maplibre-gl";
import { useEffect, useId, useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { searchApi } from "@/lib/search/api";
import type { City } from "@/lib/search/types";
import { DEFAULT_CENTER, OSM_STYLE, loadMapLibre } from "@/lib/map";
import { cn } from "@/lib/utils";

export interface Point {
  latitude: number;
  longitude: number;
}

/**
 * Where the station is: tap the map (or drag the pin) to put the pin on the entrance. A town
 * search and "Use my location" move the map there first.
 */
export function LocationPicker({ value, onChange, invalid, place = "the station" }: {
  value: Point | null;
  onChange: (point: Point, town?: City) => void;
  invalid?: boolean;
  /** What the pin marks, for the map's label and hints: "the pickup point". */
  place?: string;
}) {
  const station = place === "the station";
  const id = useId();
  const container = useRef<HTMLDivElement>(null);
  const map = useRef<MapLibreMap | null>(null);
  const marker = useRef<MapLibreMarker | null>(null);
  const changed = useRef(onChange);
  const [ready, setReady] = useState(false);
  const [text, setText] = useState("");
  const [cities, setCities] = useState<City[]>([]);
  const [locating, setLocating] = useState(false);
  const start = useRef(value);

  useEffect(() => {
    changed.current = onChange;
  });

  useEffect(() => {
    let cancelled = false;
    let destroy = () => {};
    loadMapLibre().then(({ Map, Marker, NavigationControl }) => {
      if (cancelled || !container.current) return;
      const initial = start.current;
      const instance = new Map({
        container: container.current, style: OSM_STYLE, cooperativeGestures: true,
        center: initial ? [initial.longitude, initial.latitude] : DEFAULT_CENTER, zoom: initial ? 16 : 6.5,
      });
      instance.addControl(new NavigationControl({ showCompass: false }), "top-right");
      const primary = getComputedStyle(container.current).getPropertyValue("--primary").trim();
      const pin = new Marker({ draggable: true, color: primary || undefined });
      pin.on("dragend", () => {
        const { lat, lng } = pin.getLngLat();
        changed.current({ latitude: round(lat), longitude: round(lng) });
      });
      if (initial) pin.setLngLat([initial.longitude, initial.latitude]).addTo(instance);
      instance.on("click", (event) => {
        pin.setLngLat(event.lngLat).addTo(instance);
        changed.current({ latitude: round(event.lngLat.lat), longitude: round(event.lngLat.lng) });
      });
      instance.once("load", () => !cancelled && setReady(true));
      map.current = instance;
      marker.current = pin;
      const resized = new ResizeObserver(() => instance.resize());
      resized.observe(container.current);
      destroy = () => {
        resized.disconnect();
        instance.remove();
      };
    }).catch(() => toast.error("The map couldn't load. Reload the page to try again."));
    return () => {
      cancelled = true;
      destroy();
      map.current = null;
    };
  }, []);

  // A pin set from outside (a town picked) moves the marker too.
  useEffect(() => {
    if (!value || !map.current || !marker.current) return;
    marker.current.setLngLat([value.longitude, value.latitude]).addTo(map.current);
  }, [value]);

  useEffect(() => {
    if (text.trim().length < 2) return;
    const controller = new AbortController();
    const timer = setTimeout(() => searchApi.cities(text.trim(), controller.signal).then(setCities).catch(() => undefined), 200);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [text]);

  const goTo = (city: City) => {
    setText("");
    setCities([]);
    map.current?.flyTo({ center: [city.longitude, city.latitude], zoom: 14 });
    onChange({ latitude: city.latitude, longitude: city.longitude }, city);
  };

  const locate = () => {
    if (!navigator.geolocation) {
      toast.error("Your browser can't share its location.");
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition((position) => {
      setLocating(false);
      const point = { latitude: round(position.coords.latitude), longitude: round(position.coords.longitude) };
      map.current?.flyTo({ center: [point.longitude, point.latitude], zoom: 17 });
      onChange(point);
    }, () => {
      setLocating(false);
      toast.error("We couldn't get your location. Search for the town instead.");
    }, { timeout: 10_000 });
  };

  return (
    <div className="flex flex-col gap-2">
      <div className="flex gap-2">
        <div className="relative flex-1">
          <MapPinIcon aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input aria-label="Find a town on the map" placeholder="Find the town" value={text} className="pl-9"
            role="combobox" aria-expanded={cities.length > 0} aria-controls={`${id}-towns`} autoComplete="off"
            onChange={(event) => { setText(event.target.value); if (event.target.value.trim().length < 2) setCities([]); }}
            onKeyDown={(event) => {
              if (event.key === "Enter") {
                event.preventDefault();
                if (cities[0]) goTo(cities[0]);
              }
            }} />
          {cities.length > 0 && (
            <ul id={`${id}-towns`} role="listbox" aria-label="Towns"
              className="absolute top-full right-0 left-0 z-30 mt-1 max-h-56 overflow-y-auto border bg-popover py-1 shadow-overlay">
              {cities.slice(0, 8).map((city) => (
                <li key={city.slug} role="option" aria-selected={false} onMouseDown={(event) => event.preventDefault()}
                  onClick={() => goTo(city)} className="cursor-pointer px-3 py-2 text-sm hover:bg-muted">
                  {city.name}{city.district && city.district !== city.name && <span className="text-muted-foreground"> · {city.district}</span>}
                </li>
              ))}
            </ul>
          )}
        </div>
        <Button variant="outline" onClick={locate} pending={locating}><LocateFixedIcon /> I&apos;m here</Button>
      </div>
      <div ref={container} role="application" aria-label={`Map: tap ${place}`}
        className={cn("h-80 w-full overflow-hidden border bg-subtle", invalid && "border-destructive", !ready && "animate-pulse")} />
      <p className="text-xs text-muted-foreground tabular-nums">
        {value ? `Pin at ${value.latitude.toFixed(5)}, ${value.longitude.toFixed(5)}. Drag it ${station ? "to the entrance " : ""}if it's off.`
          : `Tap the map on ${place}.${station ? " Zoom in to put it on the entrance." : ""}`}
      </p>
    </div>
  );
}

const round = (degrees: number) => Math.round(degrees * 1e6) / 1e6;
