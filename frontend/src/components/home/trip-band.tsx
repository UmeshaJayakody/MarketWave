import { ArrowRightIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { getTripStats } from "@/lib/trips/server";

const STEPS = [
  { title: "Plan your days", body: "The group, the dates, the pickup and each day's stops. Only you see it." },
  { title: "Ask a few buses", body: "Read about each crew: years driving, licence, the roads they know." },
  { title: "Confirm a price", body: "Operators price your whole trip; confirm the one you like and the bus is yours." },
];

/**
 * The trip planner on the home page: the coach on the coast road, with what the planner does and
 * how many buses are taking trips. Below lg the photo sits above the words; from lg up the words
 * sit over the sea, clear of the coach.
 */
export function TripBand() {
  return (
    <section aria-labelledby="trips-title" className="night hairline-brand relative isolate overflow-hidden">
      <div className="relative aspect-[16/10] w-full sm:aspect-[2/1] lg:absolute lg:inset-0 lg:-z-20 lg:aspect-auto">
        <Image src="/images/trips/coast-coach.jpg" alt="A white coach on a coastal road at sunset" fill sizes="100vw"
          className="object-cover object-[22%_center]" />
        <div aria-hidden className="absolute inset-x-0 bottom-0 h-1/3 bg-gradient-to-t from-[var(--night)] to-transparent lg:hidden" />
      </div>
      <div aria-hidden className="absolute inset-0 -z-10 hidden bg-[linear-gradient(270deg,rgb(6_6_7/0.92)_0%,rgb(6_6_7/0.72)_38%,rgb(6_6_7/0.12)_68%,rgb(6_6_7/0)_100%)] lg:block" />
      <Container className="flex py-12 sm:py-16 lg:min-h-[640px] lg:items-center lg:py-24">
        <div className="flex w-full max-w-xl flex-col lg:ml-auto">
          <p className="eyebrow">New · Trip planner</p>
          <h2 id="trips-title" className="title mt-3.5">Group trips, with the bus<br />and its crew.</h2>
          <p className="mt-5 text-night-subtle">
            Tours, pilgrimages, school trips, weddings and staff outings. Every bus comes with its own driver and conductor,
            so you only plan the days.
          </p>
          <ol className="mt-8 border-t border-[var(--night-border)]">
            {STEPS.map((step, index) => (
              <li key={step.title} className="grid grid-cols-[2.5rem_1fr] gap-x-4 border-b border-[var(--night-border)] py-4">
                <span className="pt-0.5 font-mono text-xs text-brand tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                <span className="flex flex-col gap-1">
                  <span className="font-semibold tracking-tight">{step.title}</span>
                  <span className="text-sm text-night-muted">{step.body}</span>
                </span>
              </li>
            ))}
          </ol>
          <Suspense fallback={<TripNumbers stats={null} />}>
            <TripNumbersLoaded />
          </Suspense>
          <div className="mt-8 flex flex-wrap gap-3">
            <Button asChild size="lg"><Link href="/account/trips/new">Plan your trip</Link></Button>
            <Button asChild size="lg" variant="outline"><Link href="/trips/buses">Find a bus <ArrowRightIcon /></Link></Button>
          </div>
        </div>
      </Container>
    </section>
  );
}

async function TripNumbersLoaded() {
  return <TripNumbers stats={await getTripStats()} />;
}

/** Buses taking trips, their operators and seats, as mono numerals; dashes until known. */
export function TripNumbers({ stats, className = "mt-6" }: {
  stats: { buses: number; operators: number; seats: number } | null;
  className?: string;
}) {
  const items = [
    { value: stats?.buses, label: "Buses taking trips" },
    { value: stats?.operators, label: "Operators" },
    { value: stats?.seats, label: "Seats" },
  ];
  return (
    <dl className={`grid grid-cols-3 ${className}`}>
      {items.map((item, index) => (
        <div key={item.label} className={`flex flex-col-reverse gap-0.5 ${index > 0 ? "border-l border-[var(--night-border)] pl-4" : "pr-4"}`}>
          <dt className="text-xs text-night-muted">{item.label}</dt>
          <dd className="font-mono text-[clamp(1.25rem,1.1rem+0.8vw,1.75rem)] font-semibold tracking-tight tabular-nums">
            {item.value == null ? "–" : item.value.toLocaleString("en")}
          </dd>
        </div>
      ))}
    </dl>
  );
}
