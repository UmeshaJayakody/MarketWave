import { ArrowLeftIcon, MapPinIcon, MessageCircleIcon, NavigationIcon, PhoneIcon, PlugZapIcon, TagIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { Button } from "@/components/ui/button";
import { whatsappNumber } from "@/lib/listings/format";
import {
  CONNECTOR_LABELS, directionsUrl, formatDay, formatKw, formatMinutes, formatServicePrice,
} from "@/lib/stations/format";
import { SCOPE_PATHS, scopeOf } from "@/lib/stations/params";
import type { StationDetail } from "@/lib/stations/types";
import { cn } from "@/lib/utils";
import { BookingPanel } from "./booking-panel";
import { LocationMap } from "./location-map";
import { HoursTable, OpenNow } from "./opening-hours";
import { RatingLine, StationTypes, TYPE_ICONS } from "./parts";
import { StationReviews } from "./station-reviews";

function Section({ id, title, children }: { id: string; title: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className="flex flex-col gap-4 border-t pt-8">
      <h2 id={id} className="heading">{title}</h2>
      {children}
    </section>
  );
}

/** Call, WhatsApp, directions and Book a time. */
function StationActions({ station, preview, className }: { station: StationDetail; preview: boolean; className?: string }) {
  return (
    <div className={cn("flex flex-col gap-6", className)}>
      <div className="flex flex-col gap-3 border p-5">
        <p className="caps text-muted-foreground">Contact</p>
        <Button asChild size="lg"><a href={`tel:${station.phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> {station.phone}</a></Button>
        {station.whatsapp && (
          <Button asChild size="lg" variant="outline">
            <a href={`https://wa.me/${whatsappNumber(station.whatsapp, "LK")}`} target="_blank" rel="noopener noreferrer">
              <MessageCircleIcon /> WhatsApp
            </a>
          </Button>
        )}
        <Button asChild size="lg" variant="outline">
          <a href={directionsUrl(station.latitude, station.longitude)} target="_blank" rel="noopener noreferrer">
            <NavigationIcon /> Get directions
          </a>
        </Button>
      </div>

      <div className="flex flex-col gap-3 border p-5">
        <p className="caps text-muted-foreground">Book a time</p>
        {preview ? (
          <p className="text-sm text-muted-foreground">Bookings open once the station is approved.</p>
        ) : (
          <BookingPanel stationId={station.id} stationName={station.name} ownerId={station.ownerId}
            services={station.services} bookingsOpen={station.bookingsOpen} />
        )}
      </div>
    </div>
  );
}

/**
 * A station's page: photos, what it does and costs, chargers, offers and reviews, with
 * contact, booking, hours and the map beside them. `preview`: its owner looking before
 * approval (booking and reviews wait until it is live).
 */
export function StationView({ station, preview = false }: { station: StationDetail; preview?: boolean }) {
  const photos = [station.coverUrl, ...station.photos].filter((url): url is string => Boolean(url))
    .map((url) => ({ id: url, thumbUrl: url, mediumUrl: url, largeUrl: url }));
  const Icon = TYPE_ICONS[station.types[0] ?? "SERVICE"];
  const offers = station.offers.filter((offer) => offer.active);

  return (
    <div className="flex flex-col gap-8">
      <Link href={SCOPE_PATHS[scopeOf(station.types)]} className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> {scopeOf(station.types) === "charging" ? "EV charging" : "Service & wash"}
      </Link>

      <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_360px]">
        <div className="flex min-w-0 flex-col gap-8">
          <header className="flex items-start gap-4">
            {station.logoUrl ? (
              <Image src={station.logoUrl} alt="" width={64} height={64} unoptimized className="size-16 shrink-0 border bg-background object-contain" />
            ) : (
              <span className="grid size-16 shrink-0 place-items-center border bg-subtle text-muted-foreground"><Icon className="size-7" /></span>
            )}
            <div className="flex min-w-0 flex-col gap-2">
              <p className="eyebrow">Station · {station.city}</p>
              <h1 className="title">{station.name}</h1>
              <StationTypes types={station.types} />
              <div className="flex flex-wrap items-center gap-x-4 gap-y-1">
                <OpenNow hours={station.hours} />
                <RatingLine average={station.rating.average} count={station.rating.count} />
              </div>
            </div>
          </header>

          {/* On phones, calling and booking come first; on wider screens they're in the column beside. */}
          <StationActions station={station} preview={preview} className="lg:hidden" />

          {photos.length > 0 && <PhotoGallery photos={photos} title={station.name} />}

          {station.description && <p className="max-w-prose whitespace-pre-line text-pretty">{station.description}</p>}

          {offers.length > 0 && (
            <Section id="offers" title="Offers">
              <ul className="grid gap-3 sm:grid-cols-2">
                {offers.map((offer) => (
                  <li key={offer.id} className="hairline-brand flex gap-4 overflow-hidden border bg-subtle p-4">
                    {offer.imageUrl && (
                      <Image src={offer.imageUrl} alt="" width={80} height={80} unoptimized className="size-20 shrink-0 object-cover" />
                    )}
                    <div className="flex min-w-0 flex-col gap-1">
                      <p className="flex items-center gap-1.5 font-semibold"><TagIcon aria-hidden className="size-4 text-primary" /> {offer.title}</p>
                      {offer.priceLabel && <p className="text-lg font-bold tabular-nums">{offer.priceLabel}</p>}
                      {offer.description && <p className="text-sm text-muted-foreground">{offer.description}</p>}
                      <p className="text-xs text-muted-foreground">Until {formatDay(offer.endsOn)}</p>
                    </div>
                  </li>
                ))}
              </ul>
            </Section>
          )}

          {station.services.length > 0 && (
            <Section id="services" title="Services and prices">
              <ul className="flex flex-col">
                {station.services.map((service) => (
                  <li key={service.key} className="flex items-start justify-between gap-4 border-b py-3 last:border-b-0">
                    <div className="flex min-w-0 flex-col gap-0.5">
                      <p className="font-medium">{service.name}</p>
                      {service.description && <p className="text-sm text-muted-foreground">{service.description}</p>}
                      {formatMinutes(service.minutes) && <p className="text-xs text-muted-foreground">About {formatMinutes(service.minutes)}</p>}
                    </div>
                    <p className="shrink-0 font-semibold tabular-nums">{formatServicePrice(service.price)}</p>
                  </li>
                ))}
              </ul>
              <p className="text-xs text-muted-foreground">Prices are from the station. &ldquo;Ask&rdquo; means it depends on the vehicle.</p>
            </Section>
          )}

          {station.chargers.length > 0 && (
            <Section id="chargers" title="Chargers">
              <ul className="grid gap-3 sm:grid-cols-2">
                {station.chargers.map((charger, index) => (
                  <li key={index} className="flex items-center gap-4 border p-4">
                    <span className="grid size-11 shrink-0 place-items-center bg-subtle text-primary"><PlugZapIcon className="size-5" /></span>
                    <div className="flex flex-col">
                      <p className="font-semibold">{CONNECTOR_LABELS[charger.connector]}</p>
                      <p className="text-sm text-muted-foreground tabular-nums">
                        {formatKw(charger.powerKw)} · {charger.howMany} {charger.howMany === 1 ? "charger" : "chargers"}
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            </Section>
          )}

          <Section id="reviews" title="Reviews">
            {preview ? (
              <p className="text-sm text-muted-foreground">Reviews open once the station is approved.</p>
            ) : (
              <StationReviews stationId={station.id} slug={station.slug} ownerId={station.ownerId} rating={station.rating} />
            )}
          </Section>
        </div>

        <aside className="flex flex-col gap-6 lg:sticky lg:top-[calc(var(--header-h)+1.5rem)] lg:self-start">
          <StationActions station={station} preview={preview} className="hidden lg:flex" />

          <div className="flex flex-col gap-2 border p-5">
            <p className="caps text-muted-foreground">Opening hours</p>
            <HoursTable hours={station.hours} />
            <p className="text-xs text-muted-foreground">Sri Lanka time.</p>
          </div>

          <div className="flex flex-col gap-3">
            <LocationMap latitude={station.latitude} longitude={station.longitude} name={station.name} />
            <p className="flex items-start gap-1.5 text-sm"><MapPinIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-muted-foreground" /> {station.address}, {station.city}</p>
          </div>
        </aside>
      </div>
    </div>
  );
}
