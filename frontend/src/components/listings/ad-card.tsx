import { CalendarIcon, CarFrontIcon, FuelIcon, GaugeIcon, MapPinIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { RelativeTime } from "@/components/ui/relative-time";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import type { AdCard as AdCardData } from "@/lib/listings/types";
import { cn } from "@/lib/utils";
import { LikeButton } from "./like-button";

/** `distanceKm` is shown when the ad comes from a search near a place. */
export function AdCard({
  ad,
  className,
  priority,
  href,
}: {
  ad: AdCardData & { distanceKm?: number | null };
  className?: string;
  priority?: boolean;
  /** Where the card leads; dealer sites link to their own branded vehicle page. */
  href?: string;
}) {
  const specs = [
    { icon: CalendarIcon, text: String(ad.manufactureYear) },
    { icon: GaugeIcon, text: formatMileage(ad.mileageKm) },
    { icon: FuelIcon, text: label(ad.fuelType) },
  ].filter((spec) => spec.text);

  return (
    <article className={cn("group relative flex flex-col overflow-hidden rounded-xl border bg-card shadow-sm transition hover:shadow-md", className)}>
      <div className="relative aspect-[4/3] overflow-hidden bg-muted">
        {ad.coverImageUrl ? (
          <Image
            src={ad.coverImageUrl}
            alt={ad.title}
            fill
            unoptimized
            priority={priority}
            sizes="(min-width: 1280px) 25vw, (min-width: 768px) 33vw, 100vw"
            className="object-cover transition duration-300 group-hover:scale-[1.03]"
          />
        ) : (
          <div className="flex size-full items-center justify-center text-muted-foreground">
            <CarFrontIcon className="size-10" />
          </div>
        )}
        <div className="absolute top-2 left-2 flex gap-1">
          {ad.status === "SOLD" && <Badge variant="destructive">Sold</Badge>}
          {ad.condition !== "USED" && <Badge variant="secondary">{label(ad.condition)}</Badge>}
        </div>
        <div className="absolute top-2 right-2">
          <LikeButton adId={ad.id} initialLiked={ad.likedByMe} initialCount={ad.likeCount} compact />
        </div>
      </div>
      <div className="flex flex-1 flex-col gap-2 p-3">
        <h3 className="line-clamp-2 font-medium leading-snug">
          <Link href={href ?? `/ads/${ad.slug}`} className="after:absolute after:inset-0">
            {ad.title}
          </Link>
        </h3>
        <p className="text-lg font-bold text-primary">
          {formatPrice(ad.price, ad.currency)}
          {ad.negotiable && <span className="ml-1 text-xs font-normal text-muted-foreground">negotiable</span>}
        </p>
        <ul className="flex flex-wrap gap-x-3 gap-y-1 text-xs text-muted-foreground">
          {specs.map(({ icon: Icon, text }) => (
            <li key={text} className="flex items-center gap-1">
              <Icon className="size-3.5" />
              {text}
            </li>
          ))}
        </ul>
        <p className="mt-auto flex items-center justify-between pt-1 text-xs text-muted-foreground">
          <span className="flex items-center gap-1">
            <MapPinIcon className="size-3.5" />
            {ad.city}
            {/* Ads placed at their city centre are 0 km from it: the city name says enough. */}
            {ad.distanceKm != null && ad.distanceKm >= 1 && (
              <span>· {ad.distanceKm.toLocaleString("en", { maximumFractionDigits: 1 })} km away</span>
            )}
          </span>
          {ad.publishedAt && <RelativeTime iso={ad.publishedAt} />}
        </p>
      </div>
    </article>
  );
}
