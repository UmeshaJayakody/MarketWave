"use client";

import { CarFrontIcon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { searchApi } from "@/lib/search/api";
import { toAdCard } from "@/lib/search/params";
import type { SearchResult } from "@/lib/search/types";
import { AdCard } from "./ad-card";

/**
 * First page comes server-rendered (fast, crawlable); further pages load in the browser
 * with the keyset cursor, so page 50 costs the database the same as page 1. A fuzzy or
 * relaxed first page asks for the same kind of follow-up pages. Callers key this component by the search, which
 * resets it when the search changes.
 */
export function AdResults({ initial, params }: { initial: SearchResult; params: Record<string, string> }) {
  const [items, setItems] = useState(initial.items);
  const [cursor, setCursor] = useState(initial.nextCursor);
  const [loading, setLoading] = useState(false);

  const loadMore = async () => {
    setLoading(true);
    try {
      const match = initial.match === "FUZZY" ? "fuzzy" : initial.match === "RELAXED" ? "relaxed" : undefined;
      const next = await searchApi.search(match ? { ...params, match } : params, cursor);
      setItems((current) => [...current, ...next.items.filter((hit) => !current.some((seen) => seen.id === hit.id))]);
      setCursor(next.nextCursor);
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
        <p className="text-lg font-semibold">No vehicles match this search</p>
        <p className="max-w-sm text-sm text-muted-foreground">
          Try a wider price range, a bigger radius or fewer filters. Save the search and we&apos;ll tell you when one is posted.
        </p>
        <Button variant="outline" asChild>
          <Link href="/vehicles">Clear all filters</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {items.map((hit, index) => (
          <li key={hit.id}>
            <AdCard ad={toAdCard(hit)} priority={index < 3} className="h-full" />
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
