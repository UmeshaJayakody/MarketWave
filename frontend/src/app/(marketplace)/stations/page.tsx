import { ArrowRightIcon, PlugZapIcon, PlusIcon, WrenchIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { Suspense, type ReactNode } from "react";
import { Figures, type Figure } from "@/components/ui/photo-hero";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { CtaPanel } from "@/components/ui/empty-state";
import { formatKw } from "@/lib/stations/format";
import { SCOPE_PATHS } from "@/lib/stations/params";
import { getStationStats } from "@/lib/stations/server";
import type { StationStats } from "@/lib/stations/types";

export const metadata: Metadata = {
  title: "Stations: EV charging, vehicle service and washes",
  description: "Find EV charging stations by connector and power, and service and wash stations with their prices. "
    + "Check opening hours and offers, and book a time online.",
  alternates: { canonical: "/stations" },
};

/** The two finders, EV charging and service and wash, each with its numbers. Old finder addresses are redirected (next.config.ts). */
export default function StationsPage() {
  return (
    <Container className="flex flex-col gap-12 pt-8 pb-16 sm:gap-16 sm:pt-12 sm:pb-24">
      <header className="flex max-w-2xl flex-col gap-3">
        <p className="eyebrow">Stations</p>
        <h1 className="title">Charging, servicing and washing, across Sri Lanka.</h1>
        <p className="text-muted-foreground">
          Every station on MarketWave is checked by our team before it shows. See what each one offers and what it costs, check it&apos;s open,
          and book a time where the station takes bookings.
        </p>
      </header>

      <div className="grid gap-6 lg:grid-cols-2">
        <Door href={SCOPE_PATHS.charging} image="/images/stations/ev-charging.jpg" focus="72% center"
          alt="A charging cable plugged into a white electric car" icon={<PlugZapIcon />} eyebrow="EV charging"
          title="Find a charger" action="Find a charger"
          figures={(stats) => [
            { value: stats?.charging.stations, label: "Stations" },
            { value: stats?.charging.chargers, label: "Chargers" },
            { value: stats?.charging.maxPowerKw == null ? null : formatKw(stats.charging.maxPowerKw), label: "Fastest" },
          ]}>
          Public chargers with each one&apos;s connectors (CCS2, Type 2, CHAdeMO, GB/T, Type 1) and power, so you know your car can plug in before you go.
        </Door>
        <Door href={SCOPE_PATHS.service} image="/images/stations/service.jpg" focus="30% center"
          alt="A mechanic's hand holding spanners over an open engine" icon={<WrenchIcon />} eyebrow="Service & wash"
          title="Book a service or wash" action="Find a station"
          figures={(stats) => [
            { value: stats?.service.stations, label: "Stations" },
            { value: stats?.service.bookable, label: "Take bookings" },
            { value: stats?.service.withOffers, label: "With offers" },
          ]}>
          Garages and wash bays with their services and prices up front. Choose a free time, and the station confirms it.
        </Door>
      </div>

      <CtaPanel eyebrow="For station owners" title="List your station free"
        action={<Button asChild variant="outline"><Link href="/account/stations/new"><PlusIcon /> List your station</Link></Button>}>
        Service, wash or charging: add your services and prices, chargers, hours and offers, and take bookings for the times you have free.
      </CtaPanel>
    </Container>
  );
}

function Door({ href, image, focus, alt, icon, eyebrow, title, action, figures, children }: {
  href: string;
  image: string;
  focus: string;
  alt: string;
  icon: ReactNode;
  eyebrow: string;
  title: string;
  action: string;
  figures: (stats: StationStats | null) => Figure[];
  children: ReactNode;
}) {
  return (
    <section aria-label={eyebrow} className="group relative flex flex-col border bg-card transition-colors hover:border-border-strong">
      <div className="relative aspect-[16/8] overflow-hidden bg-subtle">
        <Image src={image} alt={alt} fill preload sizes="(min-width: 1024px) 40rem, 100vw"
          className="object-cover transition duration-700 ease-out group-hover:scale-[1.03]" style={{ objectPosition: focus }} />
      </div>
      <div className="flex flex-1 flex-col gap-4 p-6 sm:p-7">
        <p className="eyebrow flex items-center gap-2 [&_svg]:size-4">{icon} {eyebrow}</p>
        <h2 className="heading">
          {/* The whole card is the link's target area. */}
          <Link href={href} className="after:absolute after:inset-0">{title}</Link>
        </h2>
        <p className="text-muted-foreground">{children}</p>
        <Suspense fallback={<Figures items={figures(null)} className="mt-auto" />}>
          <DoorFigures figures={figures} />
        </Suspense>
        <span className="inline-flex items-center gap-1.5 font-semibold text-primary-text">
          {action} <ArrowRightIcon aria-hidden className="size-4 transition-transform group-hover:translate-x-0.5" />
        </span>
      </div>
    </section>
  );
}

async function DoorFigures({ figures }: { figures: (stats: StationStats | null) => Figure[] }) {
  return <Figures items={figures(await getStationStats())} className="mt-auto" />;
}
