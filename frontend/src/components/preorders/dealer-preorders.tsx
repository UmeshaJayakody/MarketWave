"use client";

import { CalendarClockIcon, CarFrontIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Chip } from "@/components/ui/chip";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { arrivalLabel } from "@/lib/preorders/format";
import { useDealerPreorderAds } from "@/lib/preorders/hooks";
import type { DealerPreorderAd } from "@/lib/preorders/types";
import { PlacesBar } from "./parts";

function AdRow({ ad }: { ad: DealerPreorderAd }) {
  const arrival = arrivalLabel(ad.expectedArrival);
  const waiting = ad.registered - ad.completed;
  return (
    <li className="flex flex-col gap-4 border bg-card p-4 sm:flex-row">
      {ad.imageUrl ? (
        <Image src={ad.imageUrl} alt="" width={160} height={120} unoptimized className="aspect-[4/3] w-full shrink-0 bg-subtle object-cover sm:w-40" />
      ) : (
        <span className="flex aspect-[4/3] w-full shrink-0 items-center justify-center bg-subtle text-muted-foreground sm:w-40">
          <CarFrontIcon className="size-8" />
        </span>
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-3">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="min-w-0">
            <h2 className="font-semibold">
              <Link href={`/seller/preorders/${ad.adId}`} className="hover:text-primary-text">{ad.title}</Link>
            </h2>
            <p className="text-sm text-muted-foreground">
              {arrival ? `Arriving ${arrival}` : "Arrival not set"}
              {` · ${waiting} waiting · ${ad.completed} handed over · ${ad.deposits} ${ad.deposits === 1 ? "deposit" : "deposits"}`}
            </p>
          </div>
          {!ad.live && <Badge variant="secondary">Not live</Badge>}
        </div>
        <PlacesBar registered={ad.registered} places={ad.places} open={ad.open} />
        <ul aria-label="People per stage" className="flex flex-wrap gap-1.5">
          {ad.stages.filter((stage) => stage.people > 0).map((stage) => (
            <li key={stage.key}>
              <Chip>{stage.label} <span className="text-muted-foreground tabular-nums">{stage.people}</span></Chip>
            </li>
          ))}
        </ul>
        <Button asChild size="sm" className="self-start"><Link href={`/seller/preorders/${ad.adId}`}>Manage</Link></Button>
      </div>
    </li>
  );
}

/** The dealer's pre-order vehicles, with how their places and stages are filling. */
export function DealerPreorders() {
  const query = useDealerPreorderAds();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Pre-orders"
        description="Vehicles you've listed on pre-order. Buyers register for the places you set, and you move each person through the stages." />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<CalendarClockIcon />} title="No pre-order vehicles yet"
            action={<Button asChild variant="outline"><Link href="/sell">Post a pre-order</Link></Button>}>
            Post an ad for your store and choose &ldquo;Pre-order (on its way)&rdquo; for a vehicle that hasn&apos;t
            arrived yet.
          </EmptyState>
        }>
        {(list) => (
          <ul aria-label="Pre-order vehicles" className="flex flex-col gap-3">
            {list.map((ad) => <AdRow key={ad.adId} ad={ad} />)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
