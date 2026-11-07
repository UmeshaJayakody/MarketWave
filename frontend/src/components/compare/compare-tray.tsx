"use client";

import { useQuery } from "@tanstack/react-query";
import { CarFrontIcon, GitCompareArrowsIcon, XIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect } from "react";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api/problem";
import { compareApi } from "@/lib/compare/api";
import { compareHref } from "@/lib/compare/paths";
import { TRAY_SIZE, useCompareTray } from "@/lib/compare/store";
import { formatPrice } from "@/lib/listings/format";
import { cn } from "@/lib/utils";

/**
 * The compare tray, at the bottom of every marketplace page while it holds a vehicle: the two
 * chosen, and Compare once there are two of the same kind. Hidden on the comparison itself.
 */
export function CompareTray() {
  const pathname = usePathname();
  const items = useCompareTray((state) => state.items);
  const remove = useCompareTray((state) => state.remove);
  const clear = useCompareTray((state) => state.clear);
  const [left, right] = items;
  // Both chosen: ask for the facts now, so a car and a bike are caught before the click.
  const check = useQuery({
    queryKey: ["compare", "check", left?.slug, right?.slug],
    queryFn: () => compareApi.get(left!.slug, right!.slug),
    enabled: Boolean(left && right),
    retry: false,
    staleTime: 60_000,
  });

  useEffect(() => {
    void useCompareTray.persist.rehydrate();
  }, []);

  if (items.length === 0 || pathname.startsWith("/compare/")) return null;
  const mismatched = check.isError && isApiError(check.error) && check.error.code === "DIFFERENT_TYPES";
  const gone = check.isError && isApiError(check.error) && check.error.status === 404;

  return (
    <aside aria-label="Compare tray"
      className={cn("fixed inset-x-4 z-40 border bg-background p-3 shadow-overlay sm:inset-x-auto sm:right-4 sm:w-[25rem]",
        pathname.startsWith("/ads/") ? "bottom-24 lg:bottom-4" : "bottom-4")}>
      <div className="mb-2 flex items-center justify-between gap-2">
        <p className="flex items-center gap-1.5 text-sm font-semibold">
          <GitCompareArrowsIcon aria-hidden className="size-4 text-primary" /> Compare <span className="font-normal text-muted-foreground tabular-nums">{items.length} of {TRAY_SIZE}</span>
        </p>
        <Button variant="ghost" size="sm" className="h-7 px-2 text-xs" onClick={clear}>Clear</Button>
      </div>
      <ul className="grid grid-cols-2 gap-2">
        {Array.from({ length: TRAY_SIZE }, (_, index) => {
          const item = items[index];
          if (!item) {
            return (
              <li key={index} className="flex min-h-14 items-center justify-center border border-dashed px-2 text-center text-xs text-muted-foreground">
                Press Compare on another vehicle
              </li>
            );
          }
          return (
            <li key={item.id} className="relative flex min-w-0 items-center gap-2 border bg-subtle p-1.5">
              {item.imageUrl ? (
                <Image src={item.imageUrl} alt="" width={48} height={36} unoptimized className="h-9 w-12 shrink-0 object-cover" />
              ) : (
                <span className="grid h-9 w-12 shrink-0 place-items-center bg-muted text-muted-foreground"><CarFrontIcon className="size-4" /></span>
              )}
              <span className="min-w-0 pr-5">
                <Link href={`/ads/${item.slug}`} className="line-clamp-1 text-xs font-medium hover:text-primary">{item.title}</Link>
                {item.price != null && item.currency && <span className="block text-xs text-muted-foreground tabular-nums">{formatPrice(item.price, item.currency)}</span>}
              </span>
              <button type="button" aria-label={`Remove ${item.title}`} onClick={() => remove(item.id)}
                className="absolute top-1 right-1 grid size-5 place-items-center text-muted-foreground hover:text-foreground">
                <XIcon className="size-3.5" />
              </button>
            </li>
          );
        })}
      </ul>
      {mismatched && <p role="alert" className="mt-2 text-xs text-destructive">These are different kinds of vehicle. Compare a car with a car, a bike with a bike.</p>}
      {gone && <p role="alert" className="mt-2 text-xs text-destructive">One of these isn&apos;t on MarketWave any more. Take it out and choose another.</p>}
      {left && right && !mismatched && !gone && (
        <Button asChild className="mt-2 w-full"><Link href={compareHref(left.slug, right.slug)}>Compare these two</Link></Button>
      )}
    </aside>
  );
}
