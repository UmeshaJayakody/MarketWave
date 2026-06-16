"use client";

import { CarFrontIcon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { listingsApi, type AdFilters } from "@/lib/listings/api";
import type { AdCard as AdCardData, Page } from "@/lib/listings/types";
import { AdCard } from "./ad-card";

/**
 * First page comes server-rendered (fast, crawlable); further pages load in the browser
 * with the keyset cursor, so page 50 costs the database the same as page 1.
 * Callers key this component by the filters, which resets it when they change.
 */
export function AdResults({ initial, filters }: { initial: Page<AdCardData>; filters: AdFilters }) {
  const [items, setItems] = useState(initial.items);
  const [cursor, setCursor] = useState(initial.nextCursor);
  const [loading, setLoading] = useState(false);

  const loadMore = async () => {
    setLoading(true);
    try {
      const page = await listingsApi.search(filters, cursor);
      setItems((current) => [...current, ...page.items.filter((ad) => !current.some((seen) => seen.id === ad.id))]);
      setCursor(page.nextCursor);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setLoading(false);
    }
  };

  if (items.length === 0) {
    return (
      <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed px-6 py-16 text-center">
        <CarFrontIcon className="size-10 text-muted-foreground" />
        <p className="text-lg font-semibold">No vehicles match these filters</p>
        <p className="max-w-sm text-sm text-muted-foreground">Try a wider price range, another city, or fewer filters.</p>
        <Button variant="outline" asChild>
          <Link href="/vehicles">Clear all filters</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {items.map((ad, index) => (
          <li key={ad.id}>
            <AdCard ad={ad} priority={index < 3} className="h-full" />
          </li>
        ))}
      </ul>
      {cursor && (
        <Button variant="outline" size="lg" onClick={loadMore} disabled={loading} className="self-center">
          {loading ? "Loading..." : "Show more vehicles"}
        </Button>
      )}
    </div>
  );
}
