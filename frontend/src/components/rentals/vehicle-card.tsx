import { MapPinIcon, UserRoundIcon, UsersIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { RatingLine } from "@/components/stations/parts";
import { formatDistance } from "@/lib/stations/format";
import { TRANSMISSION_LABELS, lkr } from "@/lib/rentals/format";
import type { VehicleCard as Vehicle } from "@/lib/rentals/types";
import { CATEGORY_ICONS } from "./parts";

const DRIVER_TAGS = { SELF_DRIVE: "Self-drive", WITH_DRIVER: "With driver", EITHER: "Driver optional" } as const;

/** A vehicle in the rentals search: photo, name, seats and gearbox, driver option, price a day, owner, rating. */
export function VehicleCard({ vehicle }: { vehicle: Vehicle }) {
  const Icon = CATEGORY_ICONS[vehicle.category];
  return (
    <article className="group relative flex w-full flex-col overflow-hidden border bg-card transition-colors hover:border-foreground">
      <div className="relative aspect-[4/3] overflow-hidden bg-subtle">
        {vehicle.imageUrl ? (
          <Image src={vehicle.imageUrl} alt="" fill unoptimized sizes="(min-width: 1280px) 30vw, (min-width: 640px) 45vw, 100vw"
            className="object-cover transition-transform duration-500 motion-safe:group-hover:scale-[1.03]" />
        ) : (
          <span className="absolute inset-0 grid place-items-center text-muted-foreground"><Icon className="size-10" /></span>
        )}
        <span className="caps absolute top-3 left-3 rounded-pill bg-night px-2 py-0.5 text-[0.62rem] text-night-foreground">
          {DRIVER_TAGS[vehicle.driverOption]}
        </span>
      </div>
      <div className="flex flex-1 flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className="line-clamp-2 font-semibold leading-snug">
            <Link href={`/rentals/${vehicle.slug}`} className="after:absolute after:inset-0">{vehicle.title}</Link>
          </h3>
          {vehicle.distanceKm != null && <span className="shrink-0 text-sm font-semibold tabular-nums">{formatDistance(vehicle.distanceKm)}</span>}
        </div>
        <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
          <span className="flex items-center gap-1"><UsersIcon aria-hidden className="size-3.5" /> {vehicle.seats} seats</span>
          <span>{TRANSMISSION_LABELS[vehicle.transmission]}</span>
          {vehicle.airConditioned && <span>A/C</span>}
          <span className="flex items-center gap-1"><MapPinIcon aria-hidden className="size-3.5" /> {vehicle.city}</span>
        </p>
        <p className="flex items-center gap-1 text-xs text-muted-foreground">
          <UserRoundIcon aria-hidden className="size-3.5" /> {vehicle.hostName}
        </p>
        <div className="mt-auto flex items-end justify-between gap-3 pt-1">
          <RatingLine average={vehicle.ratingAverage} count={vehicle.ratingCount} />
          <p className="text-right">
            <span className="text-base font-bold tabular-nums">{lkr(vehicle.dailyRate)}</span>
            <span className="text-xs text-muted-foreground"> a day</span>
          </p>
        </div>
      </div>
    </article>
  );
}
