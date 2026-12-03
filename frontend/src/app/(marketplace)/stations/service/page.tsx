import { CalendarClockIcon, CarFrontIcon, CircleCheckBigIcon, PlusIcon, SearchIcon } from "lucide-react";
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
import { finderParamsOf } from "@/lib/stations/params";
import { getStationStats } from "@/lib/stations/server";
import type { StationStats } from "@/lib/stations/types";

export async function generateMetadata({ searchParams }: PageProps<"/stations/service">): Promise<Metadata> {
  const params = finderParamsOf(await searchParams);
  const filtered = Boolean(params.near || params.lat != null || params.type);
  const title = filtered ? finderTitle("service", params, params.near ? placeName(params.near) : null)
    : "Vehicle service and wash stations in Sri Lanka";
  return {
    title,
    description: `${title}: services and prices, opening hours, offers and reviews. Book a time online.`,
    alternates: { canonical: "/stations/service" },
    // Endless combinations of places and filters; the plain finder is the page to index.
    robots: params.lat != null || params.q || params.page ? { index: false, follow: true } : undefined,
  };
}

const STEPS = [
  { icon: SearchIcon, title: "Find a station", body: "Near a town or near you, with each station's services, prices, opening hours and reviews." },
  { icon: CalendarClockIcon, title: "Choose a time", body: "Pick the service and a free time. Times follow the station's hours and how many cars it takes at once." },
  { icon: CircleCheckBigIcon, title: "The station confirms", body: "It accepts your request or declines it with a message, and you're told either way." },
  { icon: CarFrontIcon, title: "Drive in", body: "Your bookings are in your account, where you can cancel if plans change. Afterwards, leave a review." },
];

export default function ServiceStationsPage(props: PageProps<"/stations/service">) {
  return (
    <>
      <StationHero id="service-title" image="/images/stations/service.jpg"
        alt="A mechanic's hand holding spanners over an open engine" focus="30% center" side="right"
        crumb="Service & wash" title="Service, repairs and washes, booked online."
        lead="Garages and wash bays across Sri Lanka, with their services and prices up front. Choose a time that suits you, and the station confirms it."
        figures={<Suspense fallback={<ServiceFigures stats={null} />}><ServiceFiguresLoaded /></Suspense>}
        actions={
          <>
            <Button asChild size="lg"><a href="#find"><SearchIcon /> Find a station</a></Button>
            <Button asChild size="lg" variant="outline"><Link href="/account/stations/new"><PlusIcon /> List your garage or wash</Link></Button>
          </>
        } />

      <Container className="flex flex-col gap-14 pt-12 pb-16 sm:gap-20 sm:pt-16 sm:pb-24">
        <section aria-labelledby="booking-title" className="flex flex-col gap-6">
          <SectionHeading id="booking-title" eyebrow="Booking" title="How booking a time works" compact
            aside="Booking is free. You pay the station for the work, as you always would." />
          <ol className="grid gap-px border bg-border sm:grid-cols-2 lg:grid-cols-4">
            {STEPS.map(({ icon: Icon, title, body }, index) => (
              <li key={title} className="flex flex-col gap-3 bg-background p-5 lg:p-6">
                <span className="flex items-center justify-between">
                  <span className="font-mono text-xs text-primary-text tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <Icon aria-hidden className="size-4 text-muted-foreground" />
                </span>
                <h3 className="text-lg font-semibold tracking-tight">{title}</h3>
                <p className="text-sm text-muted-foreground">{body}</p>
              </li>
            ))}
          </ol>
        </section>

        <section id="find" aria-labelledby="find-title" className="scroll-mt-[calc(var(--header-h)+16px)]">
          <Suspense fallback={<LogoLoader className="min-h-[60vh]" />}>
            <StationFinder scope="service" searchParams={props.searchParams} />
          </Suspense>
        </section>

        <CtaPanel eyebrow="For station owners" title="Own a garage or wash bay? List it free."
          action={<Button asChild variant="outline"><Link href="/account/stations/new"><PlusIcon /> List your station</Link></Button>}>
          Show your services and prices, opening hours and offers, and take bookings for the times you have free. An admin checks every station once before it shows.
        </CtaPanel>
      </Container>
    </>
  );
}

async function ServiceFiguresLoaded() {
  return <ServiceFigures stats={await getStationStats()} />;
}

function ServiceFigures({ stats }: { stats: StationStats | null }) {
  const service = stats?.service;
  return (
    <Figures items={[
      { value: service?.stations, label: "Stations" },
      { value: service?.bookable, label: "Take bookings" },
      { value: service?.withOffers, label: "With offers now" },
      { value: service?.towns, label: "Towns" },
    ]} />
  );
}
