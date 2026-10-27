"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { useEffect, useRef, useState } from "react";
import { OSM_STYLE, loadMapLibre } from "@/lib/map";
import { cn } from "@/lib/utils";

/** One station's pin on a small map. */
export function LocationMap({ latitude, longitude, name, className }: {
  latitude: number;
  longitude: number;
  name: string;
  className?: string;
}) {
  const container = useRef<HTMLDivElement>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let destroy = () => {};
    loadMapLibre().then(({ Map, Marker, NavigationControl }) => {
      if (cancelled || !container.current) return;
      const map = new Map({
        container: container.current, style: OSM_STYLE, center: [longitude, latitude], zoom: 15, cooperativeGestures: true,
      });
      map.addControl(new NavigationControl({ showCompass: false }), "top-right");
      // The theme's primary colour (MapLibre draws the pin itself, so it needs the value).
      const primary = getComputedStyle(container.current).getPropertyValue("--primary").trim();
      new Marker({ color: primary || undefined }).setLngLat([longitude, latitude]).addTo(map);
      const resized = new ResizeObserver(() => map.resize());
      resized.observe(container.current);
      destroy = () => {
        resized.disconnect();
        map.remove();
      };
    }).catch(() => !cancelled && setFailed(true));
    return () => {
      cancelled = true;
      destroy();
    };
  }, [latitude, longitude]);

  return (
    <div className="relative">
      <div ref={container} role="img" aria-label={`Map showing where ${name} is`}
        className={cn("h-56 w-full overflow-hidden border bg-subtle", className)} />
      {failed && (
        <p className="absolute inset-0 grid place-items-center p-4 text-center text-sm text-muted-foreground">
          The map couldn&apos;t load. Use Get directions instead.
        </p>
      )}
    </div>
  );
}
