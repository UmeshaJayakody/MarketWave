import { ArrowLeftIcon, CheckIcon, MapPinIcon, MessageCircleIcon, PhoneIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { LocationMap } from "@/components/stations/location-map";
import { RatingLine } from "@/components/stations/parts";
import { Button } from "@/components/ui/button";
import { whatsappNumber } from "@/lib/listings/format";
import {
  CATEGORY_LABELS, DRIVER_LABELS, FUEL_LABELS, HOST_KIND_LABELS, TRANSMISSION_LABELS, formatDate, lkr,
} from "@/lib/rentals/format";
import type { VehicleDetail } from "@/lib/rentals/types";
import { AvailabilityPreview } from "./availability-preview";
import { CATEGORY_ICONS } from "./parts";
import { RentalReviews } from "./rental-reviews";
import { MessageOwner, RequestPanel } from "./request-panel";

function Section({ id, title, children }: { id: string; title: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className="flex flex-col gap-4 border-t pt-8">
      <h2 id={id} className="heading">{title}</h2>
      {children}
    </section>
  );
}

function Row({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4 border-b py-2.5 last:border-b-0">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="text-right font-medium tabular-nums">{children}</dd>
    </div>
  );
}

/**
 * A vehicle for rent: photos, specs, prices and what's included, rules, free days and reviews,
 * with the request, the owner and the map beside them. `preview`: its owner looking before
 * approval (requests and reviews wait until it is live).
 */
export function VehicleView({ vehicle, preview = false }: { vehicle: VehicleDetail; preview?: boolean }) {
  const photos = vehicle.photos.map((url) => ({ id: url, thumbUrl: url, mediumUrl: url, largeUrl: url }));
  const Icon = CATEGORY_ICONS[vehicle.category];
  const host = vehicle.host;
  const driver = vehicle.driverOption !== "SELF_DRIVE" && vehicle.driverDailyRate != null;

  return (
    <div className="flex flex-col gap-8">
      <Link href="/rentals" className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> All rentals
      </Link>

      <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_360px]">
        <div className="flex min-w-0 flex-col gap-8">
          <header className="flex flex-col gap-2">
            <p className="eyebrow">For rent · {vehicle.city}</p>
            <h1 className="title">{vehicle.title}</h1>
            <p className="text-sm text-muted-foreground">
              {CATEGORY_LABELS[vehicle.category]} · {vehicle.make} {vehicle.model} {vehicle.year} · {vehicle.seats} seats ·{" "}
              {TRANSMISSION_LABELS[vehicle.transmission]} · {FUEL_LABELS[vehicle.fuel]}
              {vehicle.airConditioned && " · A/C"}
            </p>
            <RatingLine average={vehicle.rating.average} count={vehicle.rating.count} />
          </header>

          {photos.length > 0 ? <PhotoGallery photos={photos} title={vehicle.title} /> : (
            <div className="grid aspect-[16/10] place-items-center bg-subtle text-muted-foreground"><Icon className="size-16" /></div>
          )}

          {/* On phones, the request comes straight after the photos; on wider screens it's beside them. */}
          <div className="flex flex-col gap-3 border p-5 lg:hidden">
            <PriceAndRequest vehicle={vehicle} preview={preview} />
          </div>

          {(vehicle.description || vehicle.features.length > 0) && (
            <Section id="about" title="About this vehicle">
              {vehicle.description && <p className="max-w-prose whitespace-pre-line text-pretty">{vehicle.description}</p>}
              {vehicle.features.length > 0 && (
                <ul className="grid gap-2 sm:grid-cols-2">
                  {vehicle.features.map((feature) => (
                    <li key={feature} className="flex items-center gap-2 text-sm"><CheckIcon aria-hidden className="size-4 text-success" /> {feature}</li>
                  ))}
                </ul>
              )}
            </Section>
          )}

          <Section id="prices" title="Prices and what's included">
            <dl className="text-sm">
              <Row label="A day">{lkr(vehicle.dailyRate)}</Row>
              {vehicle.weeklyRate != null && <Row label="A week">{lkr(vehicle.weeklyRate)}</Row>}
              <Row label="Driver">{driver ? `${lkr(vehicle.driverDailyRate!)} a day` : "Self-drive only"}</Row>
              <Row label="Kilometres">{vehicle.kmPerDay != null ? `${vehicle.kmPerDay} a day included` : "No limit"}</Row>
              {vehicle.kmPerDay != null && vehicle.extraKmRate != null && <Row label="Each extra km">{lkr(vehicle.extraKmRate)}</Row>}
              {vehicle.deposit != null && vehicle.deposit > 0 && <Row label="Deposit (returned)">{lkr(vehicle.deposit)}</Row>}
            </dl>
            <p className="text-xs text-muted-foreground">You pay the owner directly. {DRIVER_LABELS[vehicle.driverOption]}.</p>
          </Section>

          <Section id="rules" title="Rules">
            <dl className="text-sm">
              <Row label="Rental length">
                {vehicle.minDays === vehicle.maxDays ? `${vehicle.minDays} days` : `${vehicle.minDays} to ${vehicle.maxDays} days`}
              </Row>
              {vehicle.minAge != null && vehicle.driverOption !== "WITH_DRIVER" && <Row label="Driver's age">{vehicle.minAge} or older</Row>}
              {vehicle.licenceYears != null && vehicle.driverOption !== "WITH_DRIVER" && (
                <Row label="Licence held">{vehicle.licenceYears} {vehicle.licenceYears === 1 ? "year" : "years"} or more</Row>
              )}
            </dl>
            {vehicle.rules && <p className="text-sm whitespace-pre-line">{vehicle.rules}</p>}
          </Section>

          {!preview && (
            <Section id="availability" title="Free days">
              <AvailabilityPreview vehicleId={vehicle.id} />
            </Section>
          )}

          <Section id="reviews" title="Reviews">
            {preview ? <p className="text-sm text-muted-foreground">Reviews open once the vehicle is approved.</p>
              : <RentalReviews slug={vehicle.slug} ownerId={vehicle.ownerId} />}
          </Section>
        </div>

        <aside className="flex flex-col gap-6 lg:sticky lg:top-[calc(var(--header-h)+1.5rem)] lg:self-start">
          <div className="hidden flex-col gap-3 border p-5 lg:flex">
            <PriceAndRequest vehicle={vehicle} preview={preview} />
          </div>

          <div className="flex flex-col gap-3 border p-5">
            <p className="caps text-muted-foreground">Owner</p>
            <div className="flex items-center gap-3">
              {host.logoUrl ? (
                <Image src={host.logoUrl} alt="" width={48} height={48} unoptimized className="size-12 shrink-0 border object-contain" />
              ) : (
                <span className="grid size-12 shrink-0 place-items-center border bg-subtle text-muted-foreground"><UserRoundIcon className="size-5" /></span>
              )}
              <div className="min-w-0">
                <Link href={`/rentals/owners/${host.slug}`} className="font-semibold hover:text-primary">{host.name}</Link>
                <p className="text-xs text-muted-foreground">{HOST_KIND_LABELS[host.kind]} · since {formatDate(host.memberSince.slice(0, 10))}</p>
              </div>
            </div>
            <RatingLine average={host.ratingAverage} count={host.ratingCount} />
            <Button asChild variant="outline"><a href={`tel:${host.phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> {host.phone}</a></Button>
            {host.whatsapp && (
              <Button asChild variant="outline">
                <a href={`https://wa.me/${whatsappNumber(host.whatsapp, "LK")}`} target="_blank" rel="noopener noreferrer"><MessageCircleIcon /> WhatsApp</a>
              </Button>
            )}
          </div>

          <div className="flex flex-col gap-3">
            <LocationMap latitude={vehicle.latitude} longitude={vehicle.longitude} name={vehicle.title} />
            <p className="flex items-start gap-1.5 text-sm"><MapPinIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-muted-foreground" /> Collected in {vehicle.city}</p>
          </div>
        </aside>
      </div>
    </div>
  );
}

function PriceAndRequest({ vehicle, preview }: { vehicle: VehicleDetail; preview: boolean }) {
  return (
    <>
      <p>
        <span className="text-2xl font-bold tabular-nums">{lkr(vehicle.dailyRate)}</span>
        <span className="text-sm text-muted-foreground"> a day</span>
      </p>
      <p className="text-sm text-muted-foreground">{DRIVER_LABELS[vehicle.driverOption]}
        {vehicle.driverOption !== "SELF_DRIVE" && vehicle.driverDailyRate != null && <> · driver {lkr(vehicle.driverDailyRate)} a day</>}
      </p>
      {preview ? <p className="text-sm text-muted-foreground">Requests open once the vehicle is approved.</p> : (
        <>
          <RequestPanel vehicle={vehicle} />
          <MessageOwner vehicle={vehicle} />
        </>
      )}
    </>
  );
}
