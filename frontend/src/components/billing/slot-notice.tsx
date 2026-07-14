"use client";

import { CreditCardIcon, LoaderCircleIcon } from "lucide-react";
import Link from "next/link";
import { useEffect, useRef } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { listingsApi } from "@/lib/listings/api";
import type { OwnerAd } from "@/lib/listings/types";

/**
 * A submitted ad waits a moment while commerce-service finds it a slot (an event round trip).
 * Re-reads it until it has moved on, to review, live, or "payment required".
 */
export function useSettlingAd(ad: OwnerAd, onChange: (ad: OwnerAd) => void) {
  const waiting = ad.status === "SUBMITTED";
  const report = useRef(onChange);
  useEffect(() => {
    report.current = onChange;
  });
  useEffect(() => {
    if (!waiting) return;
    let cancelled = false;
    let tries = 0;
    const timer = setInterval(async () => {
      tries += 1;
      try {
        const latest = await listingsApi.manage(ad.id);
        if (!cancelled && latest.status !== "SUBMITTED") report.current(latest);
      } catch {
        // try again on the next tick
      }
      if (tries >= 40) clearInterval(timer);
    }, 1_500);
    return () => {
      cancelled = true;
      clearInterval(timer);
    };
  }, [waiting, ad.id]);
  return waiting;
}

export function buySlotHref(ad: Pick<OwnerAd, "id" | "vehicle">) {
  return `/seller/billing?category=${ad.vehicle.categoryId}&ad=${ad.id}`;
}

/** What a submitted ad is waiting for, and what the seller can do about it. */
export function SlotNotice({ ad, onChange, compact = false }: { ad: OwnerAd; onChange: (ad: OwnerAd) => void; compact?: boolean }) {
  const waiting = useSettlingAd(ad, onChange);
  if (waiting) {
    return (
      <p className="flex items-center gap-2 text-sm text-muted-foreground" role="status">
        <LoaderCircleIcon className="size-4 animate-spin" /> Reserving an ad slot…
      </p>
    );
  }
  if (ad.status !== "PAYMENT_REQUIRED") return null;
  if (compact) {
    return (
      <Button asChild size="sm" variant="accent" className="w-fit">
        <Link href={buySlotHref(ad)}><CreditCardIcon /> Buy a slot</Link>
      </Button>
    );
  }
  return (
    <Alert>
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <p>You&apos;ve used this month&apos;s free ads for {ad.vehicle.category.toLowerCase()}. Buy a slot and this ad goes to review straight away.</p>
        <Button asChild size="sm" variant="accent" className="shrink-0">
          <Link href={buySlotHref(ad)}><CreditCardIcon /> Buy a slot</Link>
        </Button>
      </div>
    </Alert>
  );
}
