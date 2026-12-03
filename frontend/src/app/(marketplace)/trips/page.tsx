import { BusFrontIcon, CalendarDaysIcon, CircleCheckBigIcon, HandCoinsIcon, PlusIcon, RouteIcon, SearchIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { TripNumbers } from "@/components/home/trip-band";
import { LogoLoader } from "@/components/layout/logo-loader";
import { BusCard } from "@/components/trips/bus-card";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { CtaPanel } from "@/components/ui/empty-state";
import { SectionHeading } from "@/components/ui/headings";
import { getTripStats, topBuses } from "@/lib/trips/server";

export const metadata: Metadata = {
  title: "Trip planner: hire a bus with its crew",
  description: "Plan a tour, pilgrimage, school trip or staff outing day by day, ask buses that come with their driver and "
    + "conductor, compare prices for your whole trip and confirm the one you like.",
  alternates: { canonical: "/trips" },
};

const STEPS = [
  { icon: CalendarDaysIcon, title: "Plan your days", body: "Your group, your dates, where the bus picks you up, and where you go each day, with the nights away. Only you see it." },
  { icon: SearchIcon, title: "Ask a few buses", body: "Find buses free on your days with enough seats, and read about each crew: years driving, licence, the roads they know." },
  { icon: HandCoinsIcon, title: "Compare prices", body: "Each operator sees your whole schedule and sends one price for the trip, with what it includes." },
  { icon: CircleCheckBigIcon, title: "Confirm and go", body: "Confirm the price you like: the bus is booked for your days, and the others are told. Message the operator any time." },
];

export default function TripsPage() {
  return (
    <>
      <section aria-labelledby="trips-title" className="night relative isolate overflow-hidden">
        <div className="relative aspect-[16/10] w-full sm:aspect-[2/1] lg:absolute lg:inset-0 lg:-z-20 lg:aspect-auto">
          <Image src="/images/trips/coast-coach.jpg" alt="A white coach on a coastal road at sunset" fill preload sizes="100vw"
            className="object-cover object-[22%_center]" />
          <div aria-hidden className="absolute inset-x-0 bottom-0 h-1/3 bg-gradient-to-t from-[var(--night)] to-transparent lg:hidden" />
        </div>
        <div aria-hidden className="absolute inset-0 -z-10 hidden bg-[linear-gradient(270deg,rgb(6_6_7/0.92)_0%,rgb(6_6_7/0.7)_40%,rgb(6_6_7/0.1)_70%,rgb(6_6_7/0)_100%)] lg:block" />
        <Container className="flex py-10 sm:py-14 lg:min-h-[560px] lg:items-center lg:py-20">
          <div className="flex w-full max-w-xl flex-col lg:ml-auto">
            <p className="eyebrow">Trip planner</p>
            <h1 id="trips-title" className="display mt-3">Plan a group trip. Hire a bus with its crew.</h1>
            <p className="mt-5 text-night-subtle">
              Tours, pilgrimages, school trips, weddings and staff outings: every bus comes with its own driver and conductor,
              so you only plan the days.
            </p>
            <Suspense fallback={<TripNumbers stats={null} />}>
              <Numbers />
            </Suspense>
            <div className="mt-8 flex flex-wrap gap-3">
              <Button asChild size="lg"><Link href="/account/trips/new"><PlusIcon /> Plan your trip</Link></Button>
              <Button asChild size="lg" variant="outline"><Link href="/trips/buses"><BusFrontIcon /> Find a bus</Link></Button>
            </div>
          </div>
        </Container>
      </section>

      <Container className="flex flex-col gap-16 pt-10 pb-16 sm:gap-24 sm:pt-14 sm:pb-24">
        <section aria-labelledby="how-title" className="grid gap-10 lg:grid-cols-[1fr_1.1fr] lg:items-center lg:gap-16">
          <div className="flex flex-col gap-6">
            <SectionHeading id="how-title" eyebrow="How it works" title="From a plan to a booked bus" compact />
            <ol className="flex flex-col">
              {STEPS.map(({ icon: Icon, title, body }, index) => (
                <li key={title} className="flex gap-4 border-t py-5 last:border-b">
                  <span className="font-mono text-xs text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <div className="flex flex-col gap-1.5">
                    <h3 className="flex items-center gap-2 font-semibold tracking-tight"><Icon aria-hidden className="size-4 text-muted-foreground" /> {title}</h3>
                    <p className="text-sm text-muted-foreground">{body}</p>
                  </div>
                </li>
              ))}
            </ol>
          </div>
          <div className="relative aspect-[4/3] overflow-hidden bg-background">
            {/* The coach on the page's own colour in each theme, like the home page's vehicle types. */}
            <Image src="/images/types/buses-on-white.jpg" alt="A tour coach" fill sizes="(min-width: 1024px) 45vw, 100vw"
              className="object-cover dark:hidden" />
            <Image src="/images/types/buses-on-black.jpg" alt="A tour coach" fill sizes="(min-width: 1024px) 45vw, 100vw"
              className="hidden object-cover dark:block" />
          </div>
        </section>

        <section aria-labelledby="buses-title" className="flex flex-col gap-6">
          <SectionHeading id="buses-title" eyebrow="Best rated" title="Buses travellers like"
            aside={<Link href="/trips/buses" className="font-medium text-primary hover:underline">See every bus</Link>} />
          <Suspense fallback={<LogoLoader size="section" />}>
            <TopBuses />
          </Suspense>
        </section>

        <CtaPanel eyebrow="For bus operators" title="List your buses with their crew"
          action={<Button asChild variant="outline"><Link href="/account/rentals"><RouteIcon /> Start listing</Link></Button>}>
          Add your drivers and conductors, then each bus. Travellers send you their whole schedule, and you send one price for the trip. Listing is free.
        </CtaPanel>
      </Container>
    </>
  );
}

async function Numbers() {
  return <TripNumbers stats={await getTripStats()} />;
}

async function TopBuses() {
  const buses = await topBuses();
  if (buses.items.length === 0) {
    return (
      <p className="text-muted-foreground">
        Buses show here once operators list them. <Link href="/account/rentals" className="font-medium text-primary hover:underline">Own a bus?</Link>
      </p>
    );
  }
  return (
    <ul aria-label="Buses" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {buses.items.map((bus) => <li key={bus.id} className="flex"><BusCard bus={bus} /></li>)}
    </ul>
  );
}
