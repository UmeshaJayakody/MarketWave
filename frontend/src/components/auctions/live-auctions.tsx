"use client";

import { GavelIcon, TimerIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { Price } from "@/components/ui/price";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useLiveAuctions, useNow } from "@/lib/auctions/hooks";
import { FINAL_MINUTES_MS, timeLeft } from "@/lib/auctions/time";
import { cn } from "@/lib/utils";

/** Auctions running now, ending soonest first. */
export function LiveAuctions() {
  const query = useLiveAuctions();
  const now = useNow();

  return (
    <QueryState query={query}
      loading={<div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-72 rounded-xl" />)}</div>}
      isEmpty={(auctions) => auctions.length === 0}
      empty={<EmptyState icon={<GavelIcon />} title="No auctions are running right now"
        action={<Button variant="outline" asChild><Link href="/vehicles">Browse vehicles</Link></Button>}>
        Sellers can auction any live ad from My ads. New auctions appear here as they start.
      </EmptyState>}>
      {(auctions) => (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {auctions.map((auction) => (
            <li key={auction.id}>
              <Link href={`/ads/${auction.slug}`} className="group flex h-full flex-col overflow-hidden rounded-xl border bg-card transition-colors hover:border-foreground">
                <div className="relative aspect-[4/3] overflow-hidden bg-subtle">
                  {auction.imageUrl && (
                    <Image src={auction.imageUrl} alt="" fill unoptimized sizes="(min-width: 1024px) 33vw, 100vw"
                      className="object-cover transition duration-700 ease-out group-hover:scale-[1.03]" />
                  )}
                  {/* Solid, so it reads on any photo. */}
                  <span className={cn(
                    "absolute top-3 left-3 flex h-[26px] items-center gap-1.5 rounded-pill px-2.5 text-xs font-bold tabular-nums",
                    Date.parse(auction.endsAt) - now < FINAL_MINUTES_MS ? "bg-brand text-brand-foreground" : "bg-night text-night-foreground",
                  )}>
                    <TimerIcon className="size-3.5" /> {timeLeft(auction.endsAt, now)}
                  </span>
                </div>
                <div className="flex flex-1 flex-col gap-1 p-4">
                  <p className="line-clamp-1 font-semibold group-hover:text-primary">{auction.title}</p>
                  <Price amount={auction.currentPrice ?? auction.startPrice} currency={auction.currency} size="lg" />
                  <p className="text-sm text-muted-foreground">
                    {auction.bidCount === 0 ? "No bids yet" : auction.bidCount === 1 ? "1 bid" : `${auction.bidCount} bids`}
                    {auction.hasReserve && (auction.reserveMet ? " · Reserve met" : " · Reserve not met")}
                  </p>
                </div>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </QueryState>
  );
}
