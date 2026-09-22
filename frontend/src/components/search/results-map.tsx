"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { LoaderCircleIcon, MapPinOffIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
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

const PIN = "map-pin rounded-pill border border-border-strong bg-background px-2.5 py-1 text-xs font-semibold text-foreground shadow-overlay tabular-nums transition-colors hover:border-primary";

/**
 * The results on a map. Ads at the same point (ads placed at their city centre) share one pin
 * that lists them. MapLibre loads only when the map is shown. Scrolling the page never gets
 * caught by the map: it zooms with Ctrl + scroll, and on phones pans with two fingers.
 * `more`: how many are shown when the search has more results than the map takes.
 */
export function ResultsMap({ hits, more }: { hits: SearchHit[]; more?: number | null }) {
  const container = useRef<HTMLDivElement>(null);
  const router = useRouter();
  const navigate = useRef(router.push);
  const [state, setState] = useState<"loading" | "ready" | "failed">("loading");
  const placed = hits.filter((hit) => hit.latitude != null && hit.longitude != null);

  useEffect(() => {
    navigate.current = router.push;
  });

  useEffect(() => {
    let cancelled = false;
    let destroy = () => {};

    import("maplibre-gl").then(({ Map, Marker, Popup, NavigationControl, LngLatBounds, getVersion, setWorkerUrl }) => {
      if (cancelled || !container.current) return;
      // Served by us (scripts/copy-map-worker.mjs): once bundled, the library cannot find its own worker file.
      setWorkerUrl(`/vendor/maplibre-gl-worker.mjs?v=${getVersion()}`);
      const map = new Map({
        container: container.current, style: OSM_STYLE, center: DEFAULT_CENTER, zoom: 6.5, cooperativeGestures: true,
      });
      map.addControl(new NavigationControl({ showCompass: false }), "top-right");
      map.once("load", () => !cancelled && setState("ready"));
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
        pin.className = PIN;
        pin.textContent = group.length > 1 ? `${group.length} ads` : formatPriceShort(first.price, first.currency);
        pin.setAttribute("aria-label", group.length > 1 ? `${group.length} ads in ${first.city}` : `${first.title}, ${formatPrice(first.price, first.currency)}`);
        pin.setAttribute("aria-expanded", "false");

        const popup = new Popup({ offset: 18, maxWidth: "280px", className: "map-popup" })
          .setDOMContent(popupContent(group, (href) => navigate.current(href)));
        // The open pin is marked, for the eye and for screen readers.
        popup.on("open", () => {
          pin.dataset.selected = "";
          pin.setAttribute("aria-expanded", "true");
        });
        popup.on("close", () => {
          delete pin.dataset.selected;
          pin.setAttribute("aria-expanded", "false");
        });
        new Marker({ element: pin }).setLngLat(position).setPopup(popup).addTo(map);
      }
      map.fitBounds(bounds, { padding: 64, maxZoom: 12, duration: 0 });
    }).catch(() => !cancelled && setState("failed"));

    return () => {
      cancelled = true;
      destroy();
    };
  }, [hits]);

  const unplaced = hits.length - placed.length;
  return (
    <div className="flex flex-col gap-2">
      <div className="relative">
        <div ref={container} role="region" aria-label="Map of results" className="h-[70vh] min-h-96 w-full overflow-hidden rounded-xl border bg-subtle" />
        {state === "loading" && (
          <div role="status" className="pointer-events-none absolute inset-0 grid place-items-center text-sm text-muted-foreground">
            <span className="flex items-center gap-2"><LoaderCircleIcon className="size-4 motion-safe:animate-spin" /> Loading the map…</span>
          </div>
        )}
        {state === "failed" && (
          <div role="alert" className="absolute inset-0 grid place-items-center p-6 text-center text-sm text-muted-foreground">
            The map couldn&apos;t load. The list view shows the same results.
          </div>
        )}
        {state === "ready" && placed.length === 0 && (
          <div className="pointer-events-none absolute inset-x-0 top-4 flex justify-center">
            <p className="flex items-center gap-2 rounded-pill border bg-popover px-4 py-2 text-sm shadow-overlay">
              <MapPinOffIcon className="size-4 text-muted-foreground" /> None of these ads has a location to show.
            </p>
          </div>
        )}
      </div>
      <p className="text-xs text-muted-foreground">
        {more ? `Showing the first ${more} results on the map. Narrow the search, or use the list, to see them all. ` : ""}
        {unplaced > 0 ? `${unplaced} of these ads ${unplaced === 1 ? "has" : "have"} no location and ${unplaced === 1 ? "isn't" : "aren't"} on the map.` : ""}
      </p>
    </div>
  );
}

/** Built with DOM text nodes, never HTML strings: titles are seller input. Links open in the app. */
function popupContent(group: SearchHit[], open: (href: string) => void): HTMLElement {
  const list = document.createElement("ul");
  list.className = "flex max-h-64 flex-col gap-2.5 overflow-y-auto text-sm";
  for (const hit of group) {
    const item = document.createElement("li");
    const link = document.createElement("a");
    link.href = `/ads/${hit.slug}`;
    link.className = "font-semibold text-popover-foreground hover:text-primary";
    link.textContent = hit.title;
    link.addEventListener("click", (event) => {
      if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      event.preventDefault();
      open(link.pathname);
    });
    const meta = document.createElement("div");
    meta.className = "text-xs text-muted-foreground tabular-nums";
    meta.textContent = `${formatPrice(hit.price, hit.currency)} · ${hit.city}`;
    item.append(link, meta);
    list.append(item);
  }
  return list;
}
