"use client";

import { HeartIcon } from "lucide-react";
import Link from "next/link";
import { AdCard } from "@/components/listings/ad-card";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useLikedAds } from "@/lib/listings/hooks";
import { useCustomerSite, usePaths } from "@/lib/sites/customer";

export function SavedAds() {
  const query = useLikedAds();
  const site = useCustomerSite();
  const paths = usePaths();

  return (
    <div className="flex flex-col gap-4">
      <BlockHeading title={site ? "Saved vehicles" : "Saved ads"} />
      <QueryState query={query}
        loading={<div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">{Array.from({ length: 3 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] rounded-xl" />)}</div>}
        isEmpty={(ads) => ads.length === 0}
        empty={<EmptyState icon={<HeartIcon />} title="No saved ads yet"
          action={<Button asChild variant="outline"><Link href={paths.browse}>Browse vehicles</Link></Button>}>
          Tap the heart on any ad to keep it here.
        </EmptyState>}>
        {(ads) => (
          <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {ads.map((ad) => <li key={ad.id}><AdCard ad={ad} href={paths.ad(ad.slug)} className="h-full" /></li>)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
