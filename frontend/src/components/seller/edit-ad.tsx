"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeftIcon } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { listingsApi } from "@/lib/listings/api";
import { STATUS_LABELS, STATUS_VARIANTS } from "@/lib/listings/format";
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

  if (query.isPending) return <Skeleton className="h-[480px] w-full rounded-xl" />;
  if (query.isError) return <Alert variant="error">{errorMessage(query.error)}</Alert>;

  const ad = query.data;
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col gap-2">
        <Link href="/seller/ads" className="flex w-fit items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
          <ArrowLeftIcon className="size-4" /> My ads
        </Link>
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">{ad.title}</h2>
          <Badge variant={STATUS_VARIANTS[ad.status]}>{STATUS_LABELS[ad.status]}</Badge>
        </div>
      </div>
      <AdWizard key={ad.id} ad={ad} onRefresh={() => query.refetch()} />
    </div>
  );
}
