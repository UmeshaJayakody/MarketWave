import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { VehiclePreview } from "@/components/rentals/vehicle-preview";
import { VehicleView } from "@/components/rentals/vehicle-view";
import { Container } from "@/components/ui/container";
import { DRIVER_LABELS, perDay } from "@/lib/rentals/format";
import { getVehicle } from "@/lib/rentals/server";

export async function generateMetadata({ params }: PageProps<"/rentals/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const vehicle = await getVehicle(slug);
  if (!vehicle) return { title: "Vehicle for rent", robots: { index: false } };
  const description = `${vehicle.title} for rent in ${vehicle.city}: ${perDay(vehicle.dailyRate)}, ${vehicle.seats} seats. `
    + `${DRIVER_LABELS[vehicle.driverOption]}. Check free days and ask the owner.`;
  return {
    title: `${vehicle.title} for rent, ${vehicle.city}`,
    description,
    alternates: { canonical: `/rentals/${vehicle.slug}` },
    openGraph: { type: "website", title: vehicle.title, description, images: vehicle.photos[0] ? [{ url: vehicle.photos[0] }] : undefined },
  };
}

/**
 * A vehicle for rent, read on each request. One the public can't see renders in the browser
 * for its owner (a preview) and as "not found" for anyone else.
 */
export default function RentalVehiclePage(props: PageProps<"/rentals/[slug]">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-8">
      <Suspense fallback={<LogoLoader className="h-[70vh]" />}>
        <Vehicle params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Vehicle({ params }: Pick<PageProps<"/rentals/[slug]">, "params">) {
  const { slug } = await params;
  const vehicle = await getVehicle(slug);
  return vehicle ? <VehicleView vehicle={vehicle} /> : <VehiclePreview slug={slug} />;
}
