import { ArrowRightIcon, PlugZapIcon, WrenchIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Suspense, type ReactNode } from "react";
import { Figures, type Figure } from "@/components/ui/photo-hero";
import { Container } from "@/components/ui/container";
import { CONNECTOR_LABELS, formatKw } from "@/lib/stations/format";
import { SCOPE_PATHS } from "@/lib/stations/params";
import { getStationStats } from "@/lib/stations/server";
import type { StationStats } from "@/lib/stations/types";

/**
 * The stations on the home page, in a slim band: EV charging and service and wash, each with its
 * live numbers and a link to its finder, beside an illustration of a charging station.
 */
export function StationStrip() {
  return (
    <section aria-labelledby="stations-strip-title" className="border-y bg-subtle">
      <Container className="grid items-center gap-8 py-10 sm:py-12 lg:grid-cols-[minmax(0,20rem)_minmax(0,1fr)] lg:gap-14">
        <Image src="/images/stations/ev-station.png" alt="" width={1200} height={754} sizes="(min-width: 1024px) 20rem, 16rem"
          className="mx-auto h-auto w-64 lg:w-full" />
        <div className="flex flex-col gap-5">
          <div className="flex flex-wrap items-end justify-between gap-x-6 gap-y-2">
            <div className="flex flex-col gap-2">
              <p className="eyebrow">Stations</p>
              <h2 id="stations-strip-title" className="text-[clamp(1.375rem,1.2rem+0.8vw,1.875rem)] leading-tight font-bold tracking-tight">
                Charge, service and wash, near you.
              </h2>
            </div>
            <Link href="/stations" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold">
              All stations <ArrowRightIcon className="size-4" />
            </Link>
          </div>
          <Suspense fallback={<Tiles stats={null} />}>
            <TilesLoaded />
          </Suspense>
        </div>
      </Container>
    </section>
  );
}

async function TilesLoaded() {
  return <Tiles stats={await getStationStats()} />;
}

function Tiles({ stats }: { stats: StationStats | null }) {
  const connectors = stats?.charging.connectors.map((item) => CONNECTOR_LABELS[item.connector]) ?? [];
  return (
    <div className="grid gap-px border bg-border sm:grid-cols-2">
      <Tile icon={<PlugZapIcon />} label="EV charging" href={SCOPE_PATHS.charging} action="Find a charger"
        note={connectors.length ? `Connectors: ${connectors.join(", ")}` : "Chargers with their connectors and power"}
        figures={[
          { value: stats?.charging.stations, label: "Stations" },
          { value: stats?.charging.chargers, label: "Chargers" },
          { value: stats?.charging.maxPowerKw == null ? null : formatKw(stats.charging.maxPowerKw), label: "Fastest" },
        ]} />
      <Tile icon={<WrenchIcon />} label="Service & wash" href={SCOPE_PATHS.service} action="Book a service"
        note={stats ? `In ${stats.service.towns} ${stats.service.towns === 1 ? "town" : "towns"}, with prices up front` : "Garages and wash bays with their prices"}
        figures={[
          { value: stats?.service.stations, label: "Stations" },
          { value: stats?.service.bookable, label: "Take bookings" },
          { value: stats?.service.withOffers, label: "With offers" },
        ]} />
    </div>
  );
}

function Tile({ icon, label, href, action, note, figures }: {
  icon: ReactNode;
  label: string;
  href: string;
  action: string;
  note: string;
  figures: Figure[];
}) {
  return (
    <div className="group relative flex flex-col gap-3 bg-background p-5 transition-colors hover:bg-subtle">
      <h3 className="caps flex items-center gap-2 text-muted-foreground [&_svg]:size-4 [&_svg]:text-primary-text">{icon} {label}</h3>
      <Figures items={figures} small className="mt-0" />
      <p className="text-sm text-muted-foreground">{note}</p>
      {/* The whole tile is the link's target area. */}
      <Link href={href} className="mt-auto inline-flex items-center gap-1.5 text-sm font-semibold text-primary-text after:absolute after:inset-0">
        {action} <ArrowRightIcon aria-hidden className="size-4 transition-transform group-hover:translate-x-0.5" />
      </Link>
    </div>
  );
}
