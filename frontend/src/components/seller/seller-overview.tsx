"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  AlertTriangleIcon, CalendarClockIcon, CarFrontIcon, CircleCheckIcon, EyeIcon, FileClockIcon, FilePenIcon, HeartIcon, RadioIcon,
  ShipIcon, UsersIcon,
} from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { StatTile } from "@/components/ui/stat-tile";
import { useAuthStore } from "@/lib/auth/store";
import { listingsApi } from "@/lib/listings/api";
import type { AdStatus, OwnerAd } from "@/lib/listings/types";
import { usePreorderStats } from "@/lib/preorders/hooks";
import { OwnerAdRow } from "./owner-ad-row";

const SAMPLE = 50;
const count = (ads: OwnerAd[], ...statuses: AdStatus[]) => ads.filter((ad) => statuses.includes(ad.status)).length;
const needsAttention = (ad: OwnerAd) =>
  ad.status === "REJECTED" || ad.status === "PAYMENT_REQUIRED" || ad.status === "EXPIRED" || (ad.status === "DRAFT" && ad.photos.length === 0);

/** At-a-glance numbers and the ads that need the seller's action. */
export function SellerOverview() {
  const user = useAuthStore((state) => state.user);
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ["ads", "mine", "overview"], queryFn: () => listingsApi.mine(undefined, null, SAMPLE) });
  const preorders = usePreorderStats();

  return (
    <div className="flex flex-col gap-8">
      <BlockHeading title={`Welcome back, ${user?.firstName ?? ""}`.trim()}
        description={query.data?.nextCursor ? `Figures cover your ${SAMPLE} most recent ads.` : undefined}
        actions={<Button asChild variant="accent"><Link href="/sell">Post an ad</Link></Button>} />

      <QueryState query={query}
        loading={<div className="grid grid-cols-2 gap-3 lg:grid-cols-3">{Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-28 rounded-xl" />)}</div>}
        isEmpty={(page) => page.items.length === 0}
        empty={<EmptyState icon={<CarFrontIcon />} title="Your first ad is a few minutes away"
          action={<Button asChild><Link href="/sell">Post your first ad</Link></Button>}>
          Pick the vehicle, add photos and a price, and submit it for review. Your first ads each month are free.
        </EmptyState>}>
        {(page) => {
          const ads = page.items;
          const attention = ads.filter(needsAttention);
          return (
            <>
              <ul className="grid grid-cols-2 gap-3 lg:grid-cols-3">
                <li><StatTile label="Live" value={count(ads, "ACTIVE")} icon={<RadioIcon />} href="/seller/ads?status=ACTIVE" hint="Visible to buyers" /></li>
                <li><StatTile label="In review" value={count(ads, "PENDING_REVIEW")} icon={<FileClockIcon />} href="/seller/ads?status=PENDING_REVIEW" hint="With a moderator" /></li>
                <li><StatTile label="Drafts" value={count(ads, "DRAFT")} icon={<FilePenIcon />} href="/seller/ads?status=DRAFT" hint="Only you see them" /></li>
                <li><StatTile label="Need attention" value={attention.length} icon={<AlertTriangleIcon />} hint={attention.length ? "Listed below" : "All good"} /></li>
                <li><StatTile label="Views" value={ads.reduce((sum, ad) => sum + ad.viewCount, 0).toLocaleString("en")} icon={<EyeIcon />} /></li>
                <li><StatTile label="Saves" value={ads.reduce((sum, ad) => sum + ad.likeCount, 0).toLocaleString("en")} icon={<HeartIcon />} /></li>
              </ul>

              {preorders.data && preorders.data.vehicles > 0 && (
                <section className="flex flex-col gap-3" aria-labelledby="preorders-heading">
                  <h3 id="preorders-heading" className="font-semibold">Pre-orders</h3>
                  <ul className="grid grid-cols-2 gap-3 lg:grid-cols-4">
                    <li><StatTile label="On pre-order" value={preorders.data.vehicles} icon={<ShipIcon />} href="/seller/preorders" hint="Vehicles on their way" /></li>
                    <li><StatTile label="Registered" value={`${preorders.data.registered}/${preorders.data.places}`} icon={<UsersIcon />} hint="Places taken" /></li>
                    <li><StatTile label="Deposits" value={preorders.data.deposits} icon={<CalendarClockIcon />} hint="Recorded" /></li>
                    <li><StatTile label="Handed over" value={preorders.data.completed} icon={<CircleCheckIcon />} hint={`${preorders.data.active} still waiting`} /></li>
                  </ul>
                </section>
              )}

              {attention.length > 0 && (
                <section className="flex flex-col gap-3" aria-labelledby="attention-heading">
                  <h3 id="attention-heading" className="font-semibold">Needs your attention</h3>
                  <ul className="flex flex-col gap-3">
                    {attention.map((ad) => (
                      <OwnerAdRow key={ad.id} ad={ad} onChange={() => queryClient.invalidateQueries({ queryKey: ["ads", "mine"] })} />
                    ))}
                  </ul>
                </section>
              )}

              <section className="flex flex-col gap-3" aria-labelledby="recent-heading">
                <div className="flex items-center justify-between">
                  <h3 id="recent-heading" className="font-semibold">Recent ads</h3>
                  <Link href="/seller/ads" className="text-sm font-medium text-primary hover:underline">See all</Link>
                </div>
                <ul className="flex flex-col gap-3">
                  {ads.slice(0, 3).map((ad) => <OwnerAdRow key={ad.id} ad={ad} onChange={() => undefined} actions={false} />)}
                </ul>
              </section>
            </>
          );
        }}
      </QueryState>
    </div>
  );
}
