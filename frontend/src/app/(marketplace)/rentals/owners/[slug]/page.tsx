import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { OwnerPage } from "@/components/rentals/owner-page";
import { Container } from "@/components/ui/container";
import { HOST_KIND_LABELS } from "@/lib/rentals/format";
import { getOwner } from "@/lib/rentals/server";

export async function generateMetadata({ params }: PageProps<"/rentals/owners/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const page = await getOwner(slug);
  if (!page) return { title: "Rental owner", robots: { index: false } };
  const { host, vehicles } = page;
  const description = `${host.name}, ${HOST_KIND_LABELS[host.kind].toLowerCase()} in ${host.city}: ${vehicles.length} `
    + `${vehicles.length === 1 ? "vehicle" : "vehicles"} for rent, reviews and contact.`;
  return {
    title: `${host.name}: vehicles for rent in ${host.city}`,
    description,
    alternates: { canonical: `/rentals/owners/${host.slug}` },
    openGraph: { type: "website", title: host.name, description, images: host.coverUrl ? [{ url: host.coverUrl }] : undefined },
  };
}

/** An owner's page, read on each request (shown once they have a vehicle up for rent). */
export default function RentalOwnerPage(props: PageProps<"/rentals/owners/[slug]">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-8">
      <Suspense fallback={<LogoLoader className="h-[60vh]" />}>
        <Owner params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Owner({ params }: Pick<PageProps<"/rentals/owners/[slug]">, "params">) {
  const { slug } = await params;
  const page = await getOwner(slug);
  if (!page) notFound();
  return <OwnerPage page={page} />;
}
