import { BusFrontIcon, IdCardIcon, MapPinIcon, UsersIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { RatingLine } from "@/components/stations/parts";
import { formatDistance } from "@/lib/stations/format";
import { lkr } from "@/lib/rentals/format";
import { AMENITY_LABELS, LAYOUT_LABELS } from "@/lib/trips/format";
import type { BusCard as Bus } from "@/lib/trips/types";

/**
 * A bus in the search and on its operator's page: photo, name, seats, the first few amenities,
 * its driver's years, the rate a km and the rating. `trip` keeps the traveller's trip in the link.
 */
export function BusCard({ bus, trip }: { bus: Bus; trip?: string }) {
  const href = `/trips/buses/${bus.slug}${trip ? `?trip=${trip}` : ""}`;
  return (
    <article className="group relative flex w-full flex-col overflow-hidden border bg-card transition-colors hover:border-foreground">
      <div className="relative aspect-[4/3] overflow-hidden bg-subtle">
        {bus.imageUrl ? (
          <Image src={bus.imageUrl} alt="" fill unoptimized sizes="(min-width: 1280px) 30vw, (min-width: 640px) 45vw, 100vw"
            className="object-cover transition-transform duration-500 motion-safe:group-hover:scale-[1.03]" />
        ) : (
          <span className="absolute inset-0 grid place-items-center text-muted-foreground"><BusFrontIcon className="size-10" /></span>
        )}
        <span className="caps absolute top-3 left-3 rounded-pill bg-night px-2 py-0.5 text-[0.62rem] text-night-foreground">
          Driver and conductor
        </span>
      </div>
      <div className="flex flex-1 flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className="line-clamp-2 font-semibold leading-snug">
            <Link href={href} className="after:absolute after:inset-0">{bus.name}</Link>
          </h3>
          {bus.distanceKm != null && <span className="shrink-0 text-sm font-semibold tabular-nums">{formatDistance(bus.distanceKm)}</span>}
        </div>
        <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
          <span className="flex items-center gap-1"><UsersIcon aria-hidden className="size-3.5" /> {bus.seats} seats, {LAYOUT_LABELS[bus.layout]}</span>
          <span className="flex items-center gap-1"><MapPinIcon aria-hidden className="size-3.5" /> {bus.city}</span>
        </p>
        {bus.amenities.length > 0 && (
          <p className="line-clamp-1 text-xs text-muted-foreground">{bus.amenities.slice(0, 4).map((amenity) => AMENITY_LABELS[amenity]).join(" · ")}</p>
        )}
        <p className="flex items-center gap-1 text-xs text-muted-foreground">
          <IdCardIcon aria-hidden className="size-3.5" /> {bus.driverName}, {bus.driverYears} years driving · {bus.operatorName}
        </p>
        <div className="mt-auto flex items-end justify-between gap-3 pt-1">
          <RatingLine average={bus.ratingAverage} count={bus.ratingCount} />
          <p className="text-right">
            <span className="text-base font-bold tabular-nums">{lkr(bus.perKmRate)}</span>
            <span className="text-xs text-muted-foreground"> a km</span>
          </p>
        </div>
      </div>
    </article>
  );
}
