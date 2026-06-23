"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { useEffect, useRef } from "react";
import { formatPrice, formatPriceShort } from "@/lib/listings/format";
import type { SearchHit } from "@/lib/search/types";

/**
 * OpenStreetMap raster tiles: fine for development and demos. Production should use a tile
 * provider (or self-hosted tiles), per the OSM tile usage policy.
 */
const OSM_STYLE = {
  version: 8 as const,
  sources: {
    osm: {
      type: "raster" as const,
      tiles: ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
      tileSize: 256,
      maxzoom: 19,
      attribution: "© OpenStreetMap contributors",
    },
  },
  layers: [{ id: "osm", type: "raster" as const, source: "osm" }],
};

/** Sri Lanka, for an empty map. */
const DEFAULT_CENTER: [number, number] = [80.7, 7.8];

/**
 * The results on a map. Ads at the same point (ads placed at their city centre) share one
 * marker that lists them. MapLibre is loaded only when the map is shown.
 */
export function ResultsMap({ hits }: { hits: SearchHit[] }) {
  const container = useRef<HTMLDivElement>(null);

  useEffect(() => {
    let cancelled = false;
    let destroy = () => {};

    import("maplibre-gl").then(({ Map, Marker, Popup, NavigationControl, LngLatBounds, getVersion, setWorkerUrl }) => {
      if (cancelled || !container.current) return;
      // Served by us (scripts/copy-map-worker.mjs): once bundled, the library cannot find its own worker file.
      setWorkerUrl(`/vendor/maplibre-gl-worker.mjs?v=${getVersion()}`);
      const map = new Map({ container: container.current, style: OSM_STYLE, center: DEFAULT_CENTER, zoom: 6.5 });
      map.addControl(new NavigationControl({ showCompass: false }), "top-right");
      destroy = () => map.remove();

      const groups = new globalThis.Map<string, SearchHit[]>();
      for (const hit of hits) {
        if (hit.latitude == null || hit.longitude == null) continue;
        const key = `${hit.latitude.toFixed(4)},${hit.longitude.toFixed(4)}`;
        groups.set(key, [...(groups.get(key) ?? []), hit]);
      }
      if (groups.size === 0) return;

      const bounds = new LngLatBounds();
      for (const group of groups.values()) {
        const [first] = group;
        const position: [number, number] = [first.longitude!, first.latitude!];
        bounds.extend(position);

        const pin = document.createElement("button");
        pin.type = "button";
        pin.className = "rounded-full border border-primary/30 bg-background px-2.5 py-1 text-xs font-semibold text-foreground shadow-md transition hover:bg-primary hover:text-primary-foreground";
        pin.textContent = group.length > 1 ? `${group.length} ads` : formatPriceShort(first.price, first.currency);
        pin.setAttribute("aria-label", group.length > 1 ? `${group.length} ads in ${first.city}` : `${first.title}, ${formatPrice(first.price, first.currency)}`);

        new Marker({ element: pin }).setLngLat(position).setPopup(new Popup({ offset: 18, maxWidth: "260px" }).setDOMContent(popup(group))).addTo(map);
      }
      map.fitBounds(bounds, { padding: 64, maxZoom: 12, duration: 0 });
    });

    return () => {
      cancelled = true;
      destroy();
    };
  }, [hits]);

  const unplaced = hits.filter((hit) => hit.latitude == null).length;
  return (
    <div className="flex flex-col gap-2">
      <div ref={container} role="region" aria-label="Map of results" className="h-[70vh] min-h-96 w-full overflow-hidden rounded-xl border" />
      {unplaced > 0 && <p className="text-xs text-muted-foreground">{unplaced} of these ads have no location and aren&apos;t on the map.</p>}
    </div>
  );
}

/** Built with DOM text nodes, never HTML strings: titles are seller input. */
function popup(group: SearchHit[]): HTMLElement {
  const list = document.createElement("ul");
  list.className = "flex max-h-64 flex-col gap-2 overflow-y-auto text-sm text-neutral-900";
  for (const hit of group) {
    const item = document.createElement("li");
    const link = document.createElement("a");
    link.href = `/ads/${hit.slug}`;
    link.className = "font-medium hover:underline";
    link.textContent = hit.title;
    const meta = document.createElement("div");
    meta.className = "text-xs text-neutral-600";
    meta.textContent = `${formatPrice(hit.price, hit.currency)} · ${hit.city}`;
    item.append(link, meta);
    list.append(item);
  }
  return list;
}
