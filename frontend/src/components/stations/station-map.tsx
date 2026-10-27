"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { LoaderCircleIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { DEFAULT_CENTER, OSM_STYLE, loadMapLibre } from "@/lib/map";
import { TYPE_LABELS, formatDistance, formatRating } from "@/lib/stations/format";
import type { StationCard } from "@/lib/stations/types";
import { cn } from "@/lib/utils";

const PIN = "map-pin max-w-40 truncate rounded-pill border border-border-strong bg-background px-2.5 py-1 text-xs font-semibold text-foreground shadow-overlay transition-colors hover:border-primary";
const HERE = "size-4 rounded-pill border-2 border-background bg-primary shadow-overlay";

/**
 * The finder's stations on a map, each pin named, with the searched point marked. Like the
 * vehicles map: MapLibre loads only when shown, and the page scroll is never caught by it.
 */
export function StationMap({ stations, center, className }: {
  stations: StationCard[];
  /** Where the search was made from: the visitor or a town. */
  center?: { lat: number; lng: number; label: string } | null;
  className?: string;
}) {
  const container = useRef<HTMLDivElement>(null);
  const router = useRouter();
  const navigate = useRef(router.push);
  const [state, setState] = useState<"loading" | "ready" | "failed">("loading");

  useEffect(() => {
    navigate.current = router.push;
  });

  useEffect(() => {
    let cancelled = false;
    let destroy = () => {};

    loadMapLibre().then(({ Map, Marker, Popup, NavigationControl, LngLatBounds }) => {
      if (cancelled || !container.current) return;
      const map = new Map({
        container: container.current, style: OSM_STYLE, center: center ? [center.lng, center.lat] : DEFAULT_CENTER,
        zoom: center ? 11 : 6.5, cooperativeGestures: true,
      });
      map.addControl(new NavigationControl({ showCompass: false }), "top-right");
      map.once("load", () => !cancelled && setState("ready"));
      const resized = new ResizeObserver(() => map.resize());
      resized.observe(container.current);
      destroy = () => {
        resized.disconnect();
        map.remove();
      };

      const bounds = new LngLatBounds();
      if (center) {
        const here = document.createElement("span");
        here.className = HERE;
        here.setAttribute("role", "img");
        here.setAttribute("aria-label", center.label);
        new Marker({ element: here }).setLngLat([center.lng, center.lat]).addTo(map);
        bounds.extend([center.lng, center.lat]);
      }
      // Stations at the same spot (about 10 m) share one pin that lists them.
      const groups = new globalThis.Map<string, StationCard[]>();
      for (const station of stations) {
        const key = `${station.latitude.toFixed(4)},${station.longitude.toFixed(4)}`;
        groups.set(key, [...(groups.get(key) ?? []), station]);
      }
      for (const group of groups.values()) {
        const [station] = group;
        const pin = document.createElement("button");
        pin.type = "button";
        pin.className = PIN;
        pin.textContent = group.length > 1 ? `${group.length} stations` : station.name;
        pin.setAttribute("aria-label", group.length > 1 ? `${group.length} stations in ${station.city}` : `${station.name}, ${station.city}`);
        pin.setAttribute("aria-expanded", "false");
        const popup = new Popup({ offset: 18, maxWidth: "260px", className: "map-popup" })
          .setDOMContent(popupContent(group, (href) => navigate.current(href)));
        popup.on("open", () => {
          pin.dataset.selected = "";
          pin.setAttribute("aria-expanded", "true");
        });
        popup.on("close", () => {
          delete pin.dataset.selected;
          pin.setAttribute("aria-expanded", "false");
        });
        new Marker({ element: pin }).setLngLat([station.longitude, station.latitude]).setPopup(popup).addTo(map);
        bounds.extend([station.longitude, station.latitude]);
      }
      if (!bounds.isEmpty() && stations.length > 0) map.fitBounds(bounds, { padding: 64, maxZoom: 14, duration: 0 });
    }).catch(() => !cancelled && setState("failed"));

    return () => {
      cancelled = true;
      destroy();
    };
  }, [stations, center]);

  return (
    <div className="relative">
      <div ref={container} role="region" aria-label="Map of stations"
        className={cn("h-[70vh] min-h-96 w-full overflow-hidden border bg-subtle", className)} />
      {state === "loading" && (
        <div role="status" className="pointer-events-none absolute inset-0 grid place-items-center text-sm text-muted-foreground">
          <span className="flex items-center gap-2"><LoaderCircleIcon className="size-4 motion-safe:animate-spin" /> Loading the map…</span>
        </div>
      )}
      {state === "failed" && (
        <div role="alert" className="absolute inset-0 grid place-items-center p-6 text-center text-sm text-muted-foreground">
          The map couldn&apos;t load. The list shows the same stations.
        </div>
      )}
    </div>
  );
}

/** Built with DOM text nodes, never HTML strings: names are owner input. Links open in the app. */
function popupContent(group: StationCard[], open: (href: string) => void): HTMLElement {
  const list = document.createElement("ul");
  list.className = "flex max-h-64 flex-col gap-2.5 overflow-y-auto";
  for (const station of group) list.append(popupItem(station, open));
  return list;
}

function popupItem(station: StationCard, open: (href: string) => void): HTMLElement {
  const box = document.createElement("li");
  box.className = "flex flex-col gap-0.5 text-sm";
  const link = document.createElement("a");
  link.href = `/stations/${station.slug}`;
  link.className = "font-semibold text-popover-foreground hover:text-primary";
  link.textContent = station.name;
  link.addEventListener("click", (event) => {
    if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    open(link.pathname);
  });
  const meta = document.createElement("div");
  meta.className = "text-xs text-muted-foreground";
  const rating = formatRating(station.ratingAverage);
  meta.textContent = [
    station.types.map((type) => TYPE_LABELS[type]).join(", "),
    station.distanceKm != null ? formatDistance(station.distanceKm) : station.city,
    station.openNow ? "Open now" : "Closed now",
    rating ? `★ ${rating}` : null,
  ].filter(Boolean).join(" · ");
  box.append(link, meta);
  return box;
}
