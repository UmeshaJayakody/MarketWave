import { ArrowLeftIcon, MailIcon, MapPinIcon, MessageCircleIcon, PhoneIcon, StarIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { RatingLine, Stars } from "@/components/stations/parts";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { whatsappNumber } from "@/lib/listings/format";
import { HOST_KIND_LABELS, formatDate } from "@/lib/rentals/format";
import type { HostPage } from "@/lib/rentals/types";
import { BusCard } from "@/components/trips/bus-card";
import { VehicleCard } from "./vehicle-card";

/** An owner's public page: who they are, how to reach them, their vehicles and what renters say. */
export function OwnerPage({ page }: { page: HostPage }) {
  const { host, vehicles, buses, reviews } = page;
  return (
    <div className="flex flex-col gap-10">
      <Link href="/rentals/owners" className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> All rental owners
      </Link>

      <header className="relative overflow-hidden border">
        {host.coverUrl && (
          <div className="relative h-40 bg-subtle sm:h-56">
            <Image src={host.coverUrl} alt="" fill unoptimized preload sizes="100vw" className="object-cover" />
          </div>
        )}
        <div className="flex flex-col gap-5 p-5 sm:flex-row sm:items-end sm:justify-between sm:p-7">
          <div className="flex items-start gap-4">
            {host.logoUrl ? (
              <Image src={host.logoUrl} alt="" width={72} height={72} unoptimized className="size-[72px] shrink-0 border bg-background object-contain" />
            ) : (
              <span className="grid size-[72px] shrink-0 place-items-center border bg-subtle text-muted-foreground"><UserRoundIcon className="size-7" /></span>
            )}
            <div className="flex min-w-0 flex-col gap-1.5">
              <p className="eyebrow">{HOST_KIND_LABELS[host.kind]} · {host.city}</p>
              <h1 className="title">{host.name}</h1>
              <RatingLine average={host.ratingAverage} count={host.ratingCount} />
              <p className="text-xs text-muted-foreground">On MarketWave since {formatDate(host.memberSince.slice(0, 10))}</p>
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button asChild><a href={`tel:${host.phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> {host.phone}</a></Button>
            {host.whatsapp && (
              <Button asChild variant="outline">
                <a href={`https://wa.me/${whatsappNumber(host.whatsapp, "LK")}`} target="_blank" rel="noopener noreferrer"><MessageCircleIcon /> WhatsApp</a>
              </Button>
            )}
            {host.email && <Button asChild variant="outline"><a href={`mailto:${host.email}`}><MailIcon /> Email</a></Button>}
          </div>
        </div>
      </header>

      {host.about && (
        <section aria-labelledby="about" className="flex max-w-prose flex-col gap-3">
          <h2 id="about" className="heading">About</h2>
          <p className="whitespace-pre-line text-pretty">{host.about}</p>
          <p className="flex items-center gap-1.5 text-sm text-muted-foreground"><MapPinIcon aria-hidden className="size-4" /> {host.city}</p>
        </section>
      )}

      {vehicles.length > 0 && (
        <section aria-labelledby="vehicles" className="flex flex-col gap-4">
          <h2 id="vehicles" className="heading">Vehicles for rent</h2>
          <ul aria-label="Vehicles" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {vehicles.map((vehicle) => <li key={vehicle.id} className="flex"><VehicleCard vehicle={vehicle} /></li>)}
          </ul>
        </section>
      )}

      {buses.length > 0 && (
        <section aria-labelledby="buses" className="flex flex-col gap-4">
          <h2 id="buses" className="heading">Buses for trips</h2>
          <p className="-mt-2 text-sm text-muted-foreground">Each comes with its own driver and conductor.</p>
          <ul aria-label="Buses" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {buses.map((bus) => <li key={bus.id} className="flex"><BusCard bus={bus} /></li>)}
          </ul>
        </section>
      )}

      <section aria-labelledby="reviews" className="flex flex-col gap-4">
        <h2 id="reviews" className="heading">What {buses.length > 0 && vehicles.length === 0 ? "travellers" : "renters"} say</h2>
        {reviews.length === 0 ? (
          <EmptyState icon={<StarIcon />} title="No reviews yet">Renters review a vehicle once their rental is over.</EmptyState>
        ) : (
          <ul className="grid gap-3 md:grid-cols-2">
            {reviews.map((review) => (
              <li key={review.id} className="flex flex-col gap-2 border p-4">
                <p className="flex items-center justify-between gap-2">
                  <span className="font-semibold">{review.authorName}</span>
                  <span className="flex items-center gap-1.5"><Stars value={review.rating} /><span className="sr-only">{review.rating} of 5 stars</span></span>
                </p>
                {review.vehicleTitle && <p className="text-xs text-muted-foreground">About {review.vehicleTitle}</p>}
                {review.comment && <p className="text-sm">{review.comment}</p>}
                {review.reply && <p className="border-l-2 border-brand pl-3 text-sm text-muted-foreground">{review.reply}</p>}
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
