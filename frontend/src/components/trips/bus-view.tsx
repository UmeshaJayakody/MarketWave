import { ArrowLeftIcon, BusFrontIcon, MapPinIcon, MessageCircleIcon, PhoneIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { RentalReviews } from "@/components/rentals/rental-reviews";
import { LocationMap } from "@/components/stations/location-map";
import { RatingLine } from "@/components/stations/parts";
import { Button } from "@/components/ui/button";
import { whatsappNumber } from "@/lib/listings/format";
import { HOST_KIND_LABELS, formatDate, lkr } from "@/lib/rentals/format";
import { LAYOUT_LABELS, perKm } from "@/lib/trips/format";
import type { BusDetail } from "@/lib/trips/types";
import { AskBus, MessageOperator } from "./ask-bus";
import { BusAvailability } from "./bus-availability";
import { CrewCard } from "./crew-card";
import { AmenityList } from "./parts";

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

/** What the bus's rates come to for a trip, as rental-service works it out (the operator quotes the real price). */
function estimate(bus: Pick<BusDetail, "perKmRate" | "minKmPerDay" | "crewAllowance">, days: number, km: number): number {
  return Math.round(bus.perKmRate * Math.max(km, bus.minKmPerDay * days) + bus.crewAllowance * days);
}

/**
 * A bus for trips: photos, its driver and conductor with their experience, what's on board,
 * the rates, papers, booked days and reviews, with "Ask for your trip", the operator and the
 * map beside them. `preview`: its operator looking before approval (asking waits until it's live).
 */
export function BusView({ bus, preview = false }: { bus: BusDetail; preview?: boolean }) {
  const photos = bus.photos.map((url) => ({ id: url, thumbUrl: url, mediumUrl: url, largeUrl: url }));
  const operator = bus.operator;

  return (
    <div className="flex flex-col gap-8">
      <Link href="/trips/buses" className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> All buses
      </Link>

      <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_360px]">
        <div className="flex min-w-0 flex-col gap-8">
          <header className="flex flex-col gap-2">
            <p className="eyebrow">Trip bus · {bus.city}</p>
            <h1 className="title">{bus.name}</h1>
            <p className="text-sm text-muted-foreground">
              {bus.make} {bus.model} {bus.year} · {bus.seats} seats · {LAYOUT_LABELS[bus.layout]} · with its driver and conductor
            </p>
            <RatingLine average={bus.ratingAverage} count={bus.ratingCount} />
          </header>

          {photos.length > 0 ? <PhotoGallery photos={photos} title={bus.name} /> : (
            <div className="grid aspect-[16/10] place-items-center bg-subtle text-muted-foreground"><BusFrontIcon className="size-16" /></div>
          )}

          <div className="flex flex-col gap-3 border p-5 lg:hidden">
            <PriceAndAsk bus={bus} preview={preview} />
          </div>

          <Section id="crew" title="The crew">
            <p className="text-sm text-muted-foreground">The bus always travels with them: you don&apos;t drive, and you don&apos;t hire a crew.</p>
            <div className="grid gap-4 md:grid-cols-2">
              <CrewCard crew={bus.driver} />
              <CrewCard crew={bus.conductor} />
            </div>
          </Section>

          <Section id="on-board" title="On board">
            {bus.amenities.length > 0 ? <AmenityList amenities={bus.amenities} /> : <p className="text-sm text-muted-foreground">No extras listed.</p>}
            {bus.description && <p className="max-w-prose whitespace-pre-line text-pretty">{bus.description}</p>}
          </Section>

          <Section id="prices" title="Prices">
            <dl className="text-sm">
              <Row label="A kilometre">{lkr(bus.perKmRate)}</Row>
              <Row label="Kilometres a day, at least">{bus.minKmPerDay > 0 ? `${bus.minKmPerDay} km` : "No minimum"}</Row>
              <Row label="Crew allowance a day">{bus.crewAllowance > 0 ? lkr(bus.crewAllowance) : "Included"}</Row>
            </dl>
            {bus.overnightNote && <p className="text-sm">{bus.overnightNote}</p>}
            <p className="text-sm text-muted-foreground">
              A 2-day trip of 300 km comes to about <span className="font-medium text-foreground tabular-nums">{lkr(estimate(bus, 2, 300))}</span> at
              these rates. The operator sends the real price for your trip; you pay them directly.
            </p>
          </Section>

          {(bus.insurance || bus.routePermit || bus.lastServiceOn) && (
            <Section id="papers" title="Papers and upkeep">
              <dl className="text-sm">
                {bus.insurance && <Row label="Insurance">{bus.insurance}</Row>}
                {bus.routePermit && <Row label="Route permit">{bus.routePermit}</Row>}
                {bus.lastServiceOn && <Row label="Last serviced">{formatDate(bus.lastServiceOn)}</Row>}
              </dl>
            </Section>
          )}

          {!preview && (
            <Section id="availability" title="Booked days">
              <BusAvailability busId={bus.id} />
            </Section>
          )}

          <Section id="reviews" title="Reviews">
            {preview ? <p className="text-sm text-muted-foreground">Reviews open once the bus is approved.</p>
              : <RentalReviews kind="bus" slug={bus.slug} ownerId={bus.ownerId} />}
          </Section>
        </div>

        <aside className="flex flex-col gap-6 lg:sticky lg:top-[calc(var(--header-h)+1.5rem)] lg:self-start">
          <div className="hidden flex-col gap-3 border p-5 lg:flex">
            <PriceAndAsk bus={bus} preview={preview} />
          </div>

          <div className="flex flex-col gap-3 border p-5">
            <p className="caps text-muted-foreground">Operator</p>
            <div className="flex items-center gap-3">
              {operator.logoUrl ? (
                <Image src={operator.logoUrl} alt="" width={48} height={48} unoptimized className="size-12 shrink-0 border object-contain" />
              ) : (
                <span className="grid size-12 shrink-0 place-items-center border bg-subtle text-muted-foreground"><UserRoundIcon className="size-5" /></span>
              )}
              <div className="min-w-0">
                <Link href={`/rentals/owners/${operator.slug}`} className="font-semibold hover:text-primary">{operator.name}</Link>
                <p className="text-xs text-muted-foreground">{HOST_KIND_LABELS[operator.kind]} · since {formatDate(operator.memberSince.slice(0, 10))}</p>
              </div>
            </div>
            <RatingLine average={operator.ratingAverage} count={operator.ratingCount} />
            <Button asChild variant="outline"><a href={`tel:${operator.phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> {operator.phone}</a></Button>
            {operator.whatsapp && (
              <Button asChild variant="outline">
                <a href={`https://wa.me/${whatsappNumber(operator.whatsapp, "LK")}`} target="_blank" rel="noopener noreferrer"><MessageCircleIcon /> WhatsApp</a>
              </Button>
            )}
          </div>

          <div className="flex flex-col gap-3">
            <LocationMap latitude={bus.latitude} longitude={bus.longitude} name={bus.name} />
            <p className="flex items-start gap-1.5 text-sm"><MapPinIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-muted-foreground" /> Based in {bus.city}</p>
          </div>
        </aside>
      </div>
    </div>
  );
}

function PriceAndAsk({ bus, preview }: { bus: BusDetail; preview: boolean }) {
  return (
    <>
      <p>
        <span className="text-2xl font-bold tabular-nums">{lkr(bus.perKmRate)}</span>
        <span className="text-sm text-muted-foreground"> a km</span>
      </p>
      <p className="text-sm text-muted-foreground">
        {bus.seats} seats · driver and conductor included{bus.crewAllowance > 0 && <> · crew {lkr(bus.crewAllowance)} a day</>}
      </p>
      {preview ? <p className="text-sm text-muted-foreground">Travellers can ask once the bus is approved.</p> : (
        <>
          <AskBus bus={bus} />
          <MessageOperator bus={bus} />
        </>
      )}
      <p className="text-xs text-muted-foreground">{perKm(bus.perKmRate)}, at least {bus.minKmPerDay} km a day.</p>
    </>
  );
}
