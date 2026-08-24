"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertTriangleIcon, EyeIcon, FileClockIcon, FilePenIcon, HeartIcon, RadioIcon } from "lucide-react";
import Link from "next/link";
import type { ComponentType } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { listingsApi } from "@/lib/listings/api";
import type { AdStatus, OwnerAd } from "@/lib/listings/types";
import { OwnerAdRow } from "./owner-ad-row";

const SAMPLE = 50;
const count = (ads: OwnerAd[], ...statuses: AdStatus[]) => ads.filter((ad) => statuses.includes(ad.status)).length;

/** At-a-glance numbers and the ads that need the seller's action. */
export function SellerOverview() {
  const user = useAuthStore((state) => state.user);
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ["ads", "mine", "overview"], queryFn: () => listingsApi.mine(undefined, null, SAMPLE) });

  if (query.isPending) {
    return (
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
        {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-24 rounded-xl" />)}
      </div>
    );
  }
  if (query.isError) return <Alert variant="error">{errorMessage(query.error)}</Alert>;

  const ads = query.data.items;
  const attention = ads.filter((ad) => ad.status === "REJECTED" || ad.status === "PAYMENT_REQUIRED" || ad.status === "EXPIRED" || (ad.status === "DRAFT" && ad.photos.length === 0));
  const stats: { label: string; value: number; icon: ComponentType<{ className?: string }>; href?: string }[] = [
    { label: "Live", value: count(ads, "ACTIVE"), icon: RadioIcon, href: "/seller/ads?status=ACTIVE" },
    { label: "In review", value: count(ads, "SUBMITTED", "PENDING_REVIEW"), icon: FileClockIcon, href: "/seller/ads?status=PENDING_REVIEW" },
    { label: "Drafts", value: count(ads, "DRAFT"), icon: FilePenIcon, href: "/seller/ads?status=DRAFT" },
    { label: "Need attention", value: attention.length, icon: AlertTriangleIcon },
    { label: "Views", value: ads.reduce((sum, ad) => sum + ad.viewCount, 0), icon: EyeIcon },
    { label: "Saves", value: ads.reduce((sum, ad) => sum + ad.likeCount, 0), icon: HeartIcon },
  ];

  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">Welcome back, {user?.firstName}</h2>
          {query.data.nextCursor && <p className="text-sm text-muted-foreground">Figures cover your {SAMPLE} most recent ads.</p>}
        </div>
        <Button asChild variant="accent"><Link href="/sell">Post an ad</Link></Button>
      </div>

      <ul className="grid grid-cols-2 gap-3 lg:grid-cols-3">
        {stats.map(({ label, value, icon: Icon, href }) => {
          const body = (
            <Card className="h-full gap-1 p-4">
              <span className="flex items-center gap-2 text-sm text-muted-foreground"><Icon className="size-4" /> {label}</span>
              <span className="text-2xl font-bold tabular-nums">{value.toLocaleString("en")}</span>
            </Card>
          );
          return <li key={label}>{href ? <Link href={href} className="block h-full rounded-xl transition hover:ring-2 hover:ring-primary/30">{body}</Link> : body}</li>;
        })}
      </ul>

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

      {ads.length === 0 ? (
        <Card className="items-center gap-3 py-12 text-center">
          <p className="text-lg font-semibold">Your first ad is a few minutes away</p>
          <p className="text-sm text-muted-foreground">Pick the vehicle, add photos and a price, and submit it for review.</p>
          <Button asChild><Link href="/sell">Post your first ad</Link></Button>
        </Card>
      ) : (
        <section className="flex flex-col gap-3" aria-labelledby="recent-heading">
          <div className="flex items-center justify-between">
            <h3 id="recent-heading" className="font-semibold">Recent ads</h3>
            <Link href="/seller/ads" className="text-sm font-medium text-primary hover:underline">See all</Link>
          </div>
          <ul className="flex flex-col gap-3">
            {ads.slice(0, 3).map((ad) => <OwnerAdRow key={ad.id} ad={ad} onChange={() => undefined} actions={false} />)}
          </ul>
        </section>
      )}
    </div>
  );
}
