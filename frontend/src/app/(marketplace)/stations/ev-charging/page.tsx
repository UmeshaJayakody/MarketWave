import { ArrowRightIcon, PlusIcon, SearchIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { StationHero } from "@/components/stations/station-hero";
import { Figures } from "@/components/ui/photo-hero";
import { StationFinder, finderTitle } from "@/components/stations/station-finder";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { CtaPanel } from "@/components/ui/empty-state";
import { SectionHeading } from "@/components/ui/headings";
import { placeName } from "@/lib/listings/filters";
import { CONNECTORS, CONNECTOR_GUIDE, CONNECTOR_LABELS, formatKw } from "@/lib/stations/format";
import { finderHref, finderParamsOf } from "@/lib/stations/params";
import { getStationStats } from "@/lib/stations/server";
import type { StationStats } from "@/lib/stations/types";
import { cn } from "@/lib/utils";

export async function generateMetadata({ searchParams }: PageProps<"/stations/ev-charging">): Promise<Metadata> {
  const params = finderParamsOf(await searchParams);
  const filtered = Boolean(params.near || params.lat != null || params.connector);
  const title = filtered ? finderTitle("charging", params, params.near ? placeName(params.near) : null) : "EV charging stations in Sri Lanka";
  return {
    title,
    description: `${title}: every charger's connector and power, opening hours, prices and offers. Book a time where the station takes bookings.`,
    alternates: { canonical: "/stations/ev-charging" },
    // Endless combinations of places and filters; the plain finder is the page to index.
    robots: params.lat != null || params.q || params.page ? { index: false, follow: true } : undefined,
  };
}

export default function EvChargingPage(props: PageProps<"/stations/ev-charging">) {
  return (
    <>
      <StationHero id="ev-title" image="/images/stations/ev-charging.jpg"
        alt="A charging cable plugged into a white electric car, a city skyline behind" focus="72% center" side="left"
        crumb="EV charging" title="Charge your EV, wherever you drive."
        lead="Public chargers across Sri Lanka, with each one's connectors and power. See who's open now, check prices and offers, and book a time where the station takes bookings."
        figures={<Suspense fallback={<ChargingFigures stats={null} />}><ChargingFiguresLoaded /></Suspense>}
        actions={
          <>
            <Button asChild size="lg"><a href="#find"><SearchIcon /> Find a charger</a></Button>
            <Button asChild size="lg" variant="outline"><Link href="/account/stations/new"><PlusIcon /> List your charging station</Link></Button>
          </>
        } />

      <Container className="flex flex-col gap-14 pt-12 pb-16 sm:gap-20 sm:pt-16 sm:pb-24">
        <section aria-labelledby="connectors-title" className="flex flex-col gap-6">
          <SectionHeading id="connectors-title" eyebrow="Connectors" title="Which plug does your EV take?" compact
            aside="Check your car's charging port, then find the stations with that connector." />
          <Suspense fallback={<ConnectorGuide stats={null} />}>
            <ConnectorGuideLoaded />
          </Suspense>
        </section>

        <section id="find" aria-labelledby="find-title" className="scroll-mt-[calc(var(--header-h)+16px)]">
          <Suspense fallback={<LogoLoader className="min-h-[60vh]" />}>
            <StationFinder scope="charging" searchParams={props.searchParams} />
          </Suspense>
        </section>

        <CtaPanel eyebrow="For station owners" title="Run a charging station? List it free."
          action={<Button asChild variant="outline"><Link href="/account/stations/new"><PlusIcon /> List your station</Link></Button>}>
          Add each charger&apos;s connector and power, your opening hours and prices. Drivers find you by the plug they need, and an admin checks every station once before it shows.
        </CtaPanel>
      </Container>
    </>
  );
}

async function ChargingFiguresLoaded() {
  return <ChargingFigures stats={await getStationStats()} />;
}

function ChargingFigures({ stats }: { stats: StationStats | null }) {
  const charging = stats?.charging;
  return (
    <Figures items={[
      { value: charging?.stations, label: "Charging stations" },
      { value: charging?.chargers, label: "Chargers" },
      { value: charging?.maxPowerKw == null ? null : formatKw(charging.maxPowerKw), label: "Fastest charger" },
      { value: charging?.towns, label: "Towns" },
    ]} />
  );
}

async function ConnectorGuideLoaded() {
  return <ConnectorGuide stats={await getStationStats()} />;
}

/** Each connector: what it is, who uses it, and how many stations have it (a link to them). */
function ConnectorGuide({ stats }: { stats: StationStats | null }) {
  return (
    <ul className="grid gap-px border bg-border sm:grid-cols-2 lg:grid-cols-5">
      {CONNECTORS.map((connector) => {
        const found = stats?.charging.connectors.find((item) => item.connector === connector);
        const guide = CONNECTOR_GUIDE[connector];
        return (
          <li key={connector} className={cn("group relative flex flex-col gap-3 bg-background p-5", found && "transition-colors hover:bg-subtle")}>
            <h3 className="flex items-baseline justify-between gap-3">
              <span className="text-xl font-bold tracking-tight">{CONNECTOR_LABELS[connector]}</span>
              <span className="caps text-muted-foreground">{guide.current}</span>
            </h3>
            <p className="text-sm text-muted-foreground">{guide.body}</p>
            <p className="mt-auto flex items-center justify-between gap-2 border-t pt-3 text-sm">
              {found ? (
                <span className="flex flex-col tabular-nums">
                  <span className="font-semibold">{found.stations} {found.stations === 1 ? "station" : "stations"}</span>
                  <span className="text-xs text-muted-foreground">Up to {formatKw(found.maxPowerKw)}</span>
                </span>
              ) : <span className="text-muted-foreground">{stats == null ? "–" : "None listed yet"}</span>}
              {found && (
                // The whole tile is the link's target area.
                <Link href={`${finderHref("charging", { connector })}#find`}
                  className="inline-flex items-center gap-1 font-medium text-primary-text after:absolute after:inset-0">
                  Find<span className="sr-only"> {CONNECTOR_LABELS[connector]} chargers</span>
                  <ArrowRightIcon aria-hidden className="size-4 transition-transform group-hover:translate-x-0.5" />
                </Link>
              )}
            </p>
          </li>
        );
      })}
    </ul>
  );
}
