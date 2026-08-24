"use client";

import { HeartIcon } from "lucide-react";
import Link from "next/link";
import { AdCard } from "@/components/listings/ad-card";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { useLikedAds } from "@/lib/listings/hooks";

export function SavedAds() {
  const { data: ads, isPending, isError, error } = useLikedAds();

  return (
    <div className="flex flex-col gap-4">
      <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">Saved ads</h2>
      {isError && <Alert variant="error">{errorMessage(error)}</Alert>}
      {isPending ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 3 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] rounded-xl" />)}
        </div>
      ) : ads && ads.length > 0 ? (
        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {ads.map((ad) => (
            <li key={ad.id}><AdCard ad={ad} className="h-full" /></li>
          ))}
        </ul>
      ) : (
        !isError && (
          <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed py-14 text-center">
            <HeartIcon className="size-8 text-muted-foreground" />
            <p className="font-semibold">No saved ads yet</p>
            <p className="text-sm text-muted-foreground">Tap the heart on any ad to keep it here.</p>
            <Button asChild variant="outline"><Link href="/vehicles">Browse vehicles</Link></Button>
          </div>
        )
      )}
    </div>
  );
}
