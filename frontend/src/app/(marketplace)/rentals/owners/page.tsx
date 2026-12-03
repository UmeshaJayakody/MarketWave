import { StarIcon, UserRoundIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { PageHeader } from "@/components/ui/headings";
import { HOST_KIND_LABELS, formatRatingOf } from "@/lib/rentals/format";
import { getOwners } from "@/lib/rentals/server";

export const metadata: Metadata = {
  title: "Rental owners",
  description: "Rental businesses and owners renting out cars, vans and buses across Sri Lanka, with their reviews.",
};

export default function RentalOwnersPage() {
  return (
    <>
      <PageHeader eyebrow="Rentals" title="Rental owners"
        description="Businesses and people renting out their vehicles, best rated first. Each has a page with their vehicles and reviews." />
      <Container className="py-10">
        <Suspense fallback={<LogoLoader className="h-96" />}>
          <Directory />
        </Suspense>
      </Container>
    </>
  );
}

async function Directory() {
  const owners = await getOwners();
  if (owners.items.length === 0) {
    return <EmptyState icon={<UserRoundIcon />} title="No rental owners yet">Rent out your vehicle and be the first.</EmptyState>;
  }
  return (
    <ul aria-label="Rental owners" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {owners.items.map((owner) => (
        <li key={owner.id}>
          <Link href={`/rentals/owners/${owner.slug}`} className="flex h-full items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
            {owner.logoUrl ? (
              <Image src={owner.logoUrl} alt="" width={56} height={56} unoptimized className="size-14 shrink-0 border object-contain" />
            ) : (
              <span className="grid size-14 shrink-0 place-items-center border bg-subtle text-muted-foreground"><UserRoundIcon className="size-6" /></span>
            )}
            <span className="flex min-w-0 flex-col gap-1">
              <span className="truncate font-semibold">{owner.name}</span>
              <span className="text-xs text-muted-foreground">{HOST_KIND_LABELS[owner.kind]} · {owner.city}</span>
              <span className="flex items-center gap-2 text-xs">
                <span className="tabular-nums">{owner.vehicles} {owner.vehicles === 1 ? "vehicle" : "vehicles"}</span>
                {owner.ratingCount > 0 && (
                  <span className="flex items-center gap-1 tabular-nums"><StarIcon aria-hidden className="size-3 fill-brand text-brand" /> {formatRatingOf(owner.ratingAverage)} ({owner.ratingCount})</span>
                )}
              </span>
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}
