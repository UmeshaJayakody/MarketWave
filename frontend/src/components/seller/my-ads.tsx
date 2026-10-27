"use client";

import { useInfiniteQuery, useQueryClient } from "@tanstack/react-query";
import { CarFrontIcon, PlusIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Button } from "@/components/ui/button";
import { Chip } from "@/components/ui/chip";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryError } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { listingsApi } from "@/lib/listings/api";
import { listingKeys } from "@/lib/listings/hooks";
import { STATUS_TABS } from "@/lib/listings/status";
import { OwnerAdRow } from "./owner-ad-row";

export function MyAds() {
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const requested = searchParams.get("status");
  const tab = STATUS_TABS.find((candidate) => candidate.status === requested);
  const status = tab?.status;

  const ads = useInfiniteQuery({
    queryKey: listingKeys.mine(status),
    queryFn: ({ pageParam }) => listingsApi.mine(status, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
  });
  const items = ads.data?.pages.flatMap((page) => page.items) ?? [];

  const refresh = () => queryClient.invalidateQueries({ queryKey: ["ads", "mine"] });

  return (
    <div className="flex flex-col gap-5">
      <BlockHeading title="My ads"
        actions={<Button asChild variant="accent"><Link href="/sell"><PlusIcon /> Post an ad</Link></Button>} />

      <nav aria-label="Filter by status" className="-mx-1 flex gap-2 overflow-x-auto px-1 pb-1">
        {STATUS_TABS.map((option) => (
          <Chip key={option.label} variant="choice" asChild>
            <Link href={option.status ? `/seller/ads?status=${option.status}` : "/seller/ads"}
              aria-current={option.status === status ? "page" : undefined}>
              {option.label}
            </Link>
          </Chip>
        ))}
      </nav>

      {ads.isPending ? (
        <div className="flex flex-col gap-3" aria-busy>
          {Array.from({ length: 3 }, (_, i) => <Skeleton key={i} className="h-36 w-full rounded-xl" />)}
        </div>
      ) : ads.isError ? (
        <QueryError error={ads.error} retry={() => void ads.refetch()} retrying={ads.isFetching} />
      ) : items.length === 0 ? (
        status ? (
          <EmptyState icon={<CarFrontIcon />} title={`No ads under “${tab?.label}”`}
            action={<Button asChild variant="outline"><Link href="/seller/ads">See all your ads</Link></Button>} />
        ) : (
          <EmptyState icon={<CarFrontIcon />} title="You haven't posted any ads yet"
            action={<Button asChild><Link href="/sell">Post your first ad</Link></Button>}>
            It takes about five minutes, and your first ads each month are free.
          </EmptyState>
        )
      ) : (
        <ul className="flex flex-col gap-3">
          {items.map((ad) => <OwnerAdRow key={ad.id} ad={ad} onChange={() => refresh()} />)}
        </ul>
      )}

      {ads.hasNextPage && (
        <Button variant="outline" onClick={() => ads.fetchNextPage()} pending={ads.isFetchingNextPage} className="self-center">
          Show more
        </Button>
      )}
    </div>
  );
}
