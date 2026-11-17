import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { BusPreview } from "@/components/trips/bus-preview";
import { BusView } from "@/components/trips/bus-view";
import { Container } from "@/components/ui/container";
import { perKm } from "@/lib/trips/format";
import { getBus } from "@/lib/trips/server";

export async function generateMetadata({ params }: PageProps<"/trips/buses/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const bus = await getBus(slug);
  if (!bus) return { title: "Bus for trips", robots: { index: false } };
  const description = `${bus.name}, ${bus.seats} seats, based in ${bus.city}, with driver ${bus.driver.name} `
    + `(${bus.driver.yearsExperience} years) and conductor ${bus.conductor.name}. ${perKm(bus.perKmRate)}. Ask for a price for your trip.`;
  return {
    title: `${bus.name} for trips, ${bus.city}`,
    description,
    alternates: { canonical: `/trips/buses/${bus.slug}` },
    openGraph: { type: "website", title: bus.name, description, images: bus.photos[0] ? [{ url: bus.photos[0] }] : undefined },
  };
}

/**
 * A bus for trips, read on each request. One the public can't see renders in the browser for
 * its operator (a preview) and as "not found" for anyone else.
 */
export default function TripBusPage(props: PageProps<"/trips/buses/[slug]">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-8">
      <Suspense fallback={<LogoLoader className="h-[70vh]" />}>
        <Bus params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Bus({ params }: Pick<PageProps<"/trips/buses/[slug]">, "params">) {
  const { slug } = await params;
  const bus = await getBus(slug);
  return bus ? <BusView bus={bus} /> : <BusPreview slug={slug} />;
}
