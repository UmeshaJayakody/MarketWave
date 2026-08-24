"use client";

import { useInfiniteQuery, useQueryClient } from "@tanstack/react-query";
import { PlusIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { listingsApi } from "@/lib/listings/api";
import { listingKeys } from "@/lib/listings/hooks";
import { STATUS_TABS } from "@/lib/listings/status";
import { cn } from "@/lib/utils";
import { OwnerAdRow } from "./owner-ad-row";

export function MyAds() {
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const requested = searchParams.get("status");
  const status = STATUS_TABS.find((tab) => tab.status === requested)?.status;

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
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">My ads</h2>
        <Button asChild variant="accent">
          <Link href="/sell"><PlusIcon /> Post an ad</Link>
        </Button>
      </div>

      <nav aria-label="Filter by status" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
        {STATUS_TABS.map((tab) => {
          const active = tab.status === status;
          return (
            <Link
              key={tab.label}
              href={tab.status ? `/seller/ads?status=${tab.status}` : "/seller/ads"}
              aria-current={active ? "page" : undefined}
              className={cn(
                "shrink-0 rounded-pill border px-3 py-1 text-sm font-medium transition",
                active ? "border-primary bg-primary text-primary-foreground" : "hover:bg-muted",
              )}
            >
              {tab.label}
            </Link>
          );
        })}
      </nav>

      {ads.isError && <Alert variant="error">{errorMessage(ads.error)}</Alert>}

      {ads.isPending ? (
        <div className="flex flex-col gap-3">
          {Array.from({ length: 3 }, (_, i) => <Skeleton key={i} className="h-36 w-full rounded-xl" />)}
        </div>
      ) : items.length === 0 && !ads.isError ? (
        <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed py-14 text-center">
          <p className="font-semibold">{status ? "No ads here" : "You haven't posted any ads yet"}</p>
          <p className="text-sm text-muted-foreground">It takes about five minutes, and the first ads are free.</p>
          <Button asChild><Link href="/sell">Post your first ad</Link></Button>
        </div>
      ) : (
        <ul className="flex flex-col gap-3">
          {items.map((ad) => <OwnerAdRow key={ad.id} ad={ad} onChange={() => refresh()} />)}
        </ul>
      )}

      {ads.hasNextPage && (
        <Button variant="outline" onClick={() => ads.fetchNextPage()} disabled={ads.isFetchingNextPage} className="self-center">
          {ads.isFetchingNextPage ? "Loading..." : "Show more"}
        </Button>
      )}
    </div>
  );
}

