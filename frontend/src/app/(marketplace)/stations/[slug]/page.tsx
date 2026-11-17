import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { StationPreview } from "@/components/stations/station-preview";
import { StationView } from "@/components/stations/station-view";
import { Container } from "@/components/ui/container";
import { TYPE_LABELS } from "@/lib/stations/format";
import { getStation } from "@/lib/stations/server";

export async function generateMetadata({ params }: PageProps<"/stations/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const station = await getStation(slug);
  if (!station) return { title: "Station", robots: { index: false } };
  const types = station.types.map((type) => TYPE_LABELS[type].toLowerCase()).join(", ");
  const description = `${station.name} in ${station.city}: ${types}. Opening hours, prices`
    + `${station.chargers.length ? ", chargers" : ""} and reviews. Book a time online.`;
  return {
    title: `${station.name}, ${station.city}`,
    description,
    alternates: { canonical: `/stations/${station.slug}` },
    openGraph: { type: "website", title: station.name, description, images: station.coverUrl ? [{ url: station.coverUrl }] : undefined },
  };
}

/**
 * A station's public page, rendered from a cached anonymous read. A station the public can't
 * see yet renders in the browser for its owner (a preview) and as "not found" for anyone else.
 */
export default function StationPage(props: PageProps<"/stations/[slug]">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-8">
      <Suspense fallback={<LogoLoader className="h-[70vh]" />}>
        <Station params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Station({ params }: Pick<PageProps<"/stations/[slug]">, "params">) {
  const { slug } = await params;
  const station = await getStation(slug);
  return station ? <StationView station={station} /> : <StationPreview slug={slug} />;
}
