"use client";

import { CalendarClockIcon, CarFrontIcon, EyeIcon, HeartIcon } from "lucide-react";
import Link from "next/link";
import { StartAuctionDialog } from "@/components/auctions/start-auction-dialog";
import { SlotNotice } from "@/components/billing/slot-notice";
import { Button } from "@/components/ui/button";
import { Price } from "@/components/ui/price";
import { RelativeTime } from "@/components/ui/relative-time";
import { AdStatusBadge } from "@/components/ui/status-badge";
import { STATUS_HINTS } from "@/lib/listings/status";
import type { OwnerAd } from "@/lib/listings/types";
import { AdStatusActions } from "./ad-status-actions";

/** One of the seller's ads: what state it is in, how it is doing, and what to do next. */
export function OwnerAdRow({ ad, onChange, actions = true }: { ad: OwnerAd; onChange: (ad: OwnerAd | null) => void; actions?: boolean }) {
  const cover = ad.photos.filter((photo) => photo.status === "READY").sort((a, b) => a.sortOrder - b.sortOrder)[0];
  const live = ad.status === "ACTIVE" || ad.status === "SOLD";

  // Phones: a 96px photo beside the details, actions across the full width under them.
  return (
    <li className="grid grid-cols-[96px_minmax(0,1fr)] gap-x-3 gap-y-3 rounded-xl border bg-card p-3 sm:grid-cols-[160px_minmax(0,1fr)] sm:gap-x-4 sm:p-4">
      <Link href={`/seller/ads/${ad.id}`} className="relative aspect-[4/3] w-full overflow-hidden rounded-lg bg-subtle sm:row-span-2">
        {cover?.thumbUrl ? (
          // eslint-disable-next-line @next/next/no-img-element -- already a small server-made thumbnail
          <img src={cover.thumbUrl} alt="" className="size-full object-cover" loading="lazy" />
        ) : (
          <span className="flex size-full items-center justify-center text-muted-foreground"><CarFrontIcon className="size-6 sm:size-8" /></span>
        )}
      </Link>
      <div className="flex min-w-0 flex-col gap-1.5 sm:gap-2">
        <div className="flex flex-wrap items-start justify-between gap-x-2 gap-y-1">
          <div className="min-w-0">
            <Link href={live ? `/ads/${ad.slug}` : `/seller/ads/${ad.id}`} className="line-clamp-2 font-semibold hover:text-primary sm:line-clamp-1">
              {ad.title}
            </Link>
            <Price amount={ad.price} currency={ad.currency} />
          </div>
          <AdStatusBadge status={ad.status} />
        </div>
        <p className="text-sm text-muted-foreground">
          {ad.status === "REJECTED" && ad.rejectionReason ? ad.rejectionReason : STATUS_HINTS[ad.status]}
        </p>
        <p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground tabular-nums">
          <span className="flex items-center gap-1"><EyeIcon className="size-3.5" /> {ad.viewCount.toLocaleString("en")} views</span>
          <span className="flex items-center gap-1"><HeartIcon className="size-3.5" /> {ad.likeCount} saves</span>
          {ad.expiresAt && ad.status === "ACTIVE" ? (
            <span>Expires <RelativeTime iso={ad.expiresAt} /></span>
          ) : (
            <span>Created <RelativeTime iso={ad.createdAt} /></span>
          )}
        </p>
      </div>
      <div className="col-span-2 flex flex-col gap-2 sm:col-span-1 sm:col-start-2 empty:hidden">
        <SlotNotice ad={ad} onChange={onChange} compact />
        {actions && (
          <div className="flex flex-wrap items-center gap-2">
            <AdStatusActions ad={ad} onChange={onChange} />
            {ad.status === "ACTIVE" && ad.availability?.type !== "PRE_ORDER" && <StartAuctionDialog ad={ad} />}
            {ad.availability?.type === "PRE_ORDER" && (
              <Button asChild variant="outline" size="sm">
                <Link href={`/seller/preorders/${ad.id}`}><CalendarClockIcon /> Pre-orders</Link>
              </Button>
            )}
          </div>
        )}
      </div>
    </li>
  );
}
