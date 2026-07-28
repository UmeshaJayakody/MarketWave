"use client";

import { CarFrontIcon, EyeIcon, HeartIcon } from "lucide-react";
import Link from "next/link";
import { StartAuctionDialog } from "@/components/auctions/start-auction-dialog";
import { SlotNotice } from "@/components/billing/slot-notice";
import { ReservationSettingsDialog } from "@/components/preorders/reservation-settings-dialog";
import { Badge } from "@/components/ui/badge";
import { RelativeTime } from "@/components/ui/relative-time";
import { formatPrice, STATUS_LABELS, STATUS_VARIANTS } from "@/lib/listings/format";
import { STATUS_HINTS } from "@/lib/listings/status";
import type { OwnerAd } from "@/lib/listings/types";
import { AdStatusActions } from "./ad-status-actions";

/** One of the seller's ads: what state it is in, how it is doing, and what to do next. */
export function OwnerAdRow({ ad, onChange, actions = true }: { ad: OwnerAd; onChange: (ad: OwnerAd | null) => void; actions?: boolean }) {
  const cover = ad.photos.filter((photo) => photo.status === "READY").sort((a, b) => a.sortOrder - b.sortOrder)[0];
  const live = ad.status === "ACTIVE" || ad.status === "SOLD";

  return (
    <li className="flex flex-col gap-3 rounded-xl border bg-card p-3 sm:flex-row sm:p-4">
      <Link href={`/seller/ads/${ad.id}`} className="relative aspect-[4/3] w-full shrink-0 overflow-hidden rounded-lg bg-muted sm:w-40">
        {cover?.thumbUrl ? (
          // eslint-disable-next-line @next/next/no-img-element -- already a small server-made thumbnail
          <img src={cover.thumbUrl} alt="" className="size-full object-cover" loading="lazy" />
        ) : (
          <span className="flex size-full items-center justify-center text-muted-foreground"><CarFrontIcon className="size-8" /></span>
        )}
      </Link>
      <div className="flex min-w-0 flex-1 flex-col gap-2">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="min-w-0">
            <Link href={live ? `/ads/${ad.slug}` : `/seller/ads/${ad.id}`} className="line-clamp-1 font-semibold hover:underline">
              {ad.title}
            </Link>
            <p className="font-bold text-primary">{formatPrice(ad.price, ad.currency)}</p>
          </div>
          <Badge variant={STATUS_VARIANTS[ad.status]}>{STATUS_LABELS[ad.status]}</Badge>
        </div>
        <p className="text-sm text-muted-foreground">
          {ad.status === "REJECTED" && ad.rejectionReason ? ad.rejectionReason : STATUS_HINTS[ad.status]}
        </p>
        <SlotNotice ad={ad} onChange={onChange} compact />
        <p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground">
          <span className="flex items-center gap-1"><EyeIcon className="size-3.5" /> {ad.viewCount.toLocaleString("en")} views</span>
          <span className="flex items-center gap-1"><HeartIcon className="size-3.5" /> {ad.likeCount} saves</span>
          {ad.expiresAt && ad.status === "ACTIVE" ? (
            <span>Expires <RelativeTime iso={ad.expiresAt} /></span>
          ) : (
            <span>Created <RelativeTime iso={ad.createdAt} /></span>
          )}
        </p>
        {actions && (
          <div className="flex flex-wrap items-center gap-2">
            <AdStatusActions ad={ad} onChange={onChange} />
            {ad.status === "ACTIVE" && <StartAuctionDialog ad={ad} />}
            {ad.status === "ACTIVE" && <ReservationSettingsDialog ad={ad} />}
          </div>
        )}
      </div>
    </li>
  );
}
