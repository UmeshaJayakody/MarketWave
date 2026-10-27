"use client";

import { useQuery } from "@tanstack/react-query";
import { useParams } from "next/navigation";
import { BackLink } from "@/components/ui/back-link";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { AdStatusBadge } from "@/components/ui/status-badge";
import { listingsApi } from "@/lib/listings/api";
import { listingKeys } from "@/lib/listings/hooks";
import { AdWizard } from "./ad-wizard";

/** Loads the seller's ad, polling while photos are being processed into thumbnails. */
export function EditAd() {
  const { id } = useParams<{ id: string }>();
  const query = useQuery({
    queryKey: listingKeys.manage(id),
    queryFn: () => listingsApi.manage(id),
    refetchInterval: (current) =>
      current.state.data?.photos.some((photo) => photo.status === "PROCESSING") ? 1500 : false,
  });

  return (
    <QueryState query={query} loading={<Skeleton className="h-[480px] w-full rounded-xl" />}>
      {(ad) => (
        <div className="flex flex-col gap-6">
          <div className="flex flex-col gap-2">
            <BackLink href="/seller/ads">My ads</BackLink>
            <div className="flex flex-wrap items-center gap-3">
              <h2 className="heading">{ad.title}</h2>
              <AdStatusBadge status={ad.status} />
            </div>
          </div>
          <AdWizard key={ad.id} ad={ad} onRefresh={() => query.refetch()} />
        </div>
      )}
    </QueryState>
  );
}
