"use client";

import "maplibre-gl/dist/maplibre-gl.css";
import { LoaderCircleIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { formatPriceShort } from "@/lib/listings/format";
import { DEFAULT_CENTER, OSM_STYLE, loadMapLibre } from "@/lib/map";
import { lkr } from "@/lib/rentals/format";
import type { VehicleCard } from "@/lib/rentals/types";
import { formatDistance } from "@/lib/stations/format";
import { cn } from "@/lib/utils";

const PIN = "map-pin rounded-pill border border-border-strong bg-background px-2.5 py-1 text-xs font-semibold text-foreground shadow-overlay tabular-nums transition-colors hover:border-primary";
const HERE = "size-4 rounded-pill border-2 border-background bg-primary shadow-overlay";

/**
 * Vehicles for rent on a map, each pin with its price a day; vehicles collected at the same spot
 * share one pin that lists them. MapLibre loads only when shown; the page scroll is never caught.
 */
export function RentalMap({ vehicles, center, className }: {
  vehicles: VehicleCard[];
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
      const groups = new globalThis.Map<string, VehicleCard[]>();
      for (const vehicle of vehicles) {
        const key = `${vehicle.latitude.toFixed(4)},${vehicle.longitude.toFixed(4)}`;
        groups.set(key, [...(groups.get(key) ?? []), vehicle]);
      }
      for (const group of groups.values()) {
        const [first] = group;
        const pin = document.createElement("button");
        pin.type = "button";
        pin.className = PIN;
        pin.textContent = group.length > 1 ? `${group.length} vehicles` : `${formatPriceShort(first.dailyRate, "LKR")}/day`;
        pin.setAttribute("aria-label", group.length > 1 ? `${group.length} vehicles in ${first.city}`
          : `${first.title}, ${lkr(first.dailyRate)} a day`);
        pin.setAttribute("aria-expanded", "false");
        const popup = new Popup({ offset: 18, maxWidth: "280px", className: "map-popup" })
          .setDOMContent(popupContent(group, (href) => navigate.current(href)));
        popup.on("open", () => {
          pin.dataset.selected = "";
          pin.setAttribute("aria-expanded", "true");
        });
        popup.on("close", () => {
          delete pin.dataset.selected;
          pin.setAttribute("aria-expanded", "false");
        });
        new Marker({ element: pin }).setLngLat([first.longitude, first.latitude]).setPopup(popup).addTo(map);
        bounds.extend([first.longitude, first.latitude]);
      }
      if (vehicles.length > 0) map.fitBounds(bounds, { padding: 64, maxZoom: 13, duration: 0 });
    }).catch(() => !cancelled && setState("failed"));

    return () => {
      cancelled = true;
      destroy();
    };
  }, [vehicles, center]);

  return (
    <div className="relative">
      <div ref={container} role="region" aria-label="Map of vehicles for rent"
        className={cn("h-[70vh] min-h-96 w-full overflow-hidden border bg-subtle", className)} />
      {state === "loading" && (
        <div role="status" className="pointer-events-none absolute inset-0 grid place-items-center text-sm text-muted-foreground">
          <span className="flex items-center gap-2"><LoaderCircleIcon className="size-4 motion-safe:animate-spin" /> Loading the map…</span>
        </div>
      )}
      {state === "failed" && (
        <div role="alert" className="absolute inset-0 grid place-items-center p-6 text-center text-sm text-muted-foreground">
          The map couldn&apos;t load. The list shows the same vehicles.
        </div>
      )}
    </div>
  );
}

/** Built with DOM text nodes, never HTML strings: titles are owner input. Links open in the app. */
function popupContent(group: VehicleCard[], open: (href: string) => void): HTMLElement {
  const list = document.createElement("ul");
  list.className = "flex max-h-64 flex-col gap-2.5 overflow-y-auto text-sm";
  for (const vehicle of group) {
    const item = document.createElement("li");
    const link = document.createElement("a");
    link.href = `/rentals/${vehicle.slug}`;
    link.className = "font-semibold text-popover-foreground hover:text-primary";
    link.textContent = vehicle.title;
    link.addEventListener("click", (event) => {
      if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      event.preventDefault();
      open(link.pathname);
    });
    const meta = document.createElement("div");
    meta.className = "text-xs text-muted-foreground tabular-nums";
    meta.textContent = [`${lkr(vehicle.dailyRate)} a day`, `${vehicle.seats} seats`,
      vehicle.distanceKm != null ? formatDistance(vehicle.distanceKm) : vehicle.city].join(" · ");
    item.append(link, meta);
    list.append(item);
  }
  return list;
}
