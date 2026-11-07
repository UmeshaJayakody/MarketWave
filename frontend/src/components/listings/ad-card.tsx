import { CarFrontIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { RelativeTime } from "@/components/ui/relative-time";
import { StatusBadge } from "@/components/ui/status-badge";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import type { AdCard as AdCardData } from "@/lib/listings/types";
import { arrivalLabel, placesLabel, preOrderOf } from "@/lib/preorders/format";
import { cn } from "@/lib/utils";
import { CompareButton } from "@/components/compare/compare-button";
import { LikeButton } from "./like-button";

/** `distanceKm` is shown when the ad comes from a search near a place. */
export function AdCard({
  ad,
  className,
  priority,
  href,
  likeable = true,
  comparable = true,
  showPrice = true,
}: {
  ad: AdCardData & { distanceKm?: number | null };
  className?: string;
  /** Load the photo first (cards in the first row). */
  priority?: boolean;
  /** Where the card leads; dealer sites link to their own branded vehicle page. */
  href?: string;
  /** The heart; dealer sites' stock lists leave it out (their customers save from the vehicle's page). */
  likeable?: boolean;
  /** Compare (the tray is MarketWave's): dealer sites leave it out. */
  comparable?: boolean;
  /** A dealer can hide prices on their site. */
  showPrice?: boolean;
}) {
  const specs = [String(ad.manufactureYear), formatMileage(ad.mileageKm), label(ad.fuelType)].filter(Boolean);
  const preOrder = preOrderOf(ad);
  const arrival = preOrder ? arrivalLabel(preOrder.expectedArrival) : null;
  const places = preOrder ? placesLabel(preOrder) : null;

  return (
    <article className={cn("group relative flex flex-col overflow-hidden rounded-xl border bg-card transition-colors hover:border-foreground", className)}>
      <div className="relative aspect-[4/3] overflow-hidden bg-night">
        {ad.coverImageUrl ? (
          <Image
            src={ad.coverImageUrl}
            alt={ad.title}
            fill
            unoptimized
            preload={priority}
            sizes="(min-width: 1280px) 25vw, (min-width: 768px) 33vw, 100vw"
            className="object-cover transition duration-700 ease-out group-hover:scale-[1.03]"
          />
        ) : (
          <div className="flex size-full items-center justify-center text-night-muted">
            <CarFrontIcon className="size-10" />
          </div>
        )}
        <div className="absolute top-2.5 left-2.5 flex gap-1.5">
          {ad.status === "SOLD" && <StatusBadge tone="sold" className="ring-1 ring-white/40">Sold</StatusBadge>}
          {preOrder && <Badge className="border-transparent bg-brand text-brand-foreground">Pre-order</Badge>}
          {ad.condition !== "USED" && <Badge className="border-transparent bg-night text-night-foreground">{label(ad.condition)}</Badge>}
        </div>
        {comparable && ad.status !== "SOLD" && (
          <div className="absolute right-2.5 bottom-2.5">
            <CompareButton item={{ id: ad.id, slug: ad.slug, title: ad.title, imageUrl: ad.coverImageUrl, price: ad.price, currency: ad.currency }} />
          </div>
        )}
        {likeable && (
          <div className="absolute top-2 right-2">
            <LikeButton adId={ad.id} initialLiked={ad.likedByMe} initialCount={ad.likeCount} compact />
          </div>
        )}
      </div>
      <div className="flex flex-1 flex-col gap-2 px-3.5 pt-3.5 pb-3">
        <h3 className="line-clamp-2 leading-snug font-semibold tracking-[-0.01em]">
          <Link href={href ?? `/ads/${ad.slug}`} className="after:absolute after:inset-0">
            {ad.title}
          </Link>
        </h3>
        {showPrice && (
          <p className="text-xl font-bold tracking-[-0.02em] tabular-nums">
            {formatPrice(ad.price, ad.currency)}
            {ad.negotiable && <span className="ml-1.5 text-xs font-medium tracking-normal text-muted-foreground">negotiable</span>}
          </p>
        )}
        {preOrder && (
          <p className="flex flex-wrap items-center gap-x-2 text-[0.78rem]">
            {arrival && <span className="font-medium">Arriving {arrival}</span>}
            {places && (
              <span className={cn("font-medium", places.endsWith("left") ? "text-primary-text" : "text-muted-foreground")}>
                {arrival && "· "}{places}
              </span>
            )}
          </p>
        )}
        <ul className="flex flex-wrap items-center text-[0.78rem] text-muted-foreground tabular-nums">
          {specs.map((text, index) => (
            <li key={text} className={cn(index > 0 && "before:mx-2 before:inline-block before:h-2.5 before:w-px before:bg-border before:align-middle before:content-['']")}>
              {text}
            </li>
          ))}
        </ul>
      </div>
      <p className="flex items-center justify-between gap-2 border-t px-3.5 py-2.5 text-xs text-muted-foreground">
        <span className="truncate">
          {ad.city}
          {/* Ads placed at their city centre are 0 km from it: the city name says enough. */}
          {ad.distanceKm != null && ad.distanceKm >= 1 && (
            <> · {ad.distanceKm.toLocaleString("en", { maximumFractionDigits: 1 })} km</>
          )}
        </span>
        {ad.publishedAt && <RelativeTime iso={ad.publishedAt} />}
      </p>
    </article>
  );
}
