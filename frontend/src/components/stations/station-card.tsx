import { MapPinIcon, TagIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { CONNECTOR_LABELS, formatDistance, formatKw } from "@/lib/stations/format";
import type { StationCard as Station } from "@/lib/stations/types";
import { RatingLine, StationTypes, TYPE_ICONS } from "./parts";

/** A station in the finder's list: photo, name, what it does, how far, rating, open now, offers. */
export function StationCard({ station }: { station: Station }) {
  const Icon = TYPE_ICONS[station.types[0] ?? "SERVICE"];
  return (
    <article className="group relative flex w-full flex-col overflow-hidden border bg-card transition-colors hover:border-foreground">
      <div className="relative aspect-[16/9] overflow-hidden bg-subtle">
        {station.coverUrl ? (
          <Image src={station.coverUrl} alt="" fill unoptimized sizes="(min-width: 1280px) 30vw, (min-width: 640px) 45vw, 100vw"
            className="object-cover transition-transform duration-500 motion-safe:group-hover:scale-[1.03]" />
        ) : (
          <span className="absolute inset-0 grid place-items-center text-muted-foreground"><Icon className="size-10" /></span>
        )}
        <span className="absolute top-3 left-3 flex flex-wrap gap-1.5">
          <span className={station.openNow
            ? "caps rounded-pill bg-success px-2 py-0.5 text-[0.62rem] text-white"
            : "caps rounded-pill bg-night px-2 py-0.5 text-[0.62rem] text-night-foreground"}>
            {station.openNow ? "Open now" : "Closed now"}
          </span>
          {station.hasOffer && (
            <span className="caps flex items-center gap-1 rounded-pill bg-brand px-2 py-0.5 text-[0.62rem] text-brand-foreground">
              <TagIcon aria-hidden className="size-3" /> Offer
            </span>
          )}
        </span>
      </div>
      <div className="flex flex-1 flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className="line-clamp-2 font-semibold leading-snug">
            <Link href={`/stations/${station.slug}`} className="after:absolute after:inset-0">{station.name}</Link>
          </h3>
          {station.distanceKm != null && (
            <span className="shrink-0 text-sm font-semibold tabular-nums">{formatDistance(station.distanceKm)}</span>
          )}
        </div>
        <StationTypes types={station.types} />
        <p className="flex items-center gap-1 text-sm text-muted-foreground"><MapPinIcon aria-hidden className="size-3.5" /> {station.city}</p>
        {station.connectors.length > 0 && (
          <p className="text-xs text-muted-foreground">
            {station.connectors.map((connector) => CONNECTOR_LABELS[connector]).join(" · ")}
            {station.maxPowerKw != null && <> · up to <span className="font-medium text-foreground">{formatKw(station.maxPowerKw)}</span></>}
          </p>
        )}
        <RatingLine average={station.ratingAverage} count={station.ratingCount} className="mt-auto pt-1" />
      </div>
    </article>
  );
}
