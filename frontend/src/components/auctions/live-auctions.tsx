"use client";

import { GavelIcon, TimerIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Skeleton } from "@/components/ui/skeleton";
import { useLiveAuctions, useNow } from "@/lib/auctions/hooks";
import { FINAL_MINUTES_MS, timeLeft } from "@/lib/auctions/time";
import { formatPrice } from "@/lib/listings/format";
import { cn } from "@/lib/utils";

/** Auctions running now, ending soonest first. */
export function LiveAuctions() {
  const { data, isPending } = useLiveAuctions();
  const now = useNow();

  if (isPending) {
    return (
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {[0, 1, 2].map((i) => <Skeleton key={i} className="h-72" />)}
      </div>
    );
  }
  if (!data || data.length === 0) {
    return (
      <div className="flex flex-col items-center gap-2 rounded-xl border px-6 py-16 text-center text-muted-foreground">
        <GavelIcon className="size-10" />
        <p>No auctions are running right now. Sellers can auction any live ad from My ads.</p>
      </div>
    );
  }
  return (
    <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {data.map((auction) => (
        <li key={auction.id}>
          <Link href={`/ads/${auction.slug}`} className="group flex h-full flex-col overflow-hidden rounded-xl border bg-card transition-colors hover:border-foreground">
            <div className="relative aspect-[4/3] bg-muted">
              {auction.imageUrl && (
                <Image src={auction.imageUrl} alt="" fill unoptimized sizes="(min-width: 1024px) 33vw, 100vw" className="object-cover" />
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
              <p className="text-xl font-bold tracking-[-0.02em] tabular-nums">
                {formatPrice(auction.currentPrice ?? auction.startPrice, auction.currency)}
              </p>
              <p className="text-sm text-muted-foreground">
                {auction.bidCount === 0 ? "No bids yet" : auction.bidCount === 1 ? "1 bid" : `${auction.bidCount} bids`}
                {auction.hasReserve && (auction.reserveMet ? " · Reserve met" : " · Reserve not met")}
              </p>
            </div>
          </Link>
        </li>
      ))}
    </ul>
  );
}
