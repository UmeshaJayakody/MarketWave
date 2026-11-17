"use client";

import { useCustomerSite } from "@/lib/sites/customer";
import { cn } from "@/lib/utils";
import { MARK_PATH, MARK_VIEW_BOX } from "./logo";

const SIZES = {
  /** A whole page or the main part of one. */
  page: { box: "py-24", mark: "size-14", ring: "size-12" },
  /** A list, a panel or a card's content. */
  section: { box: "py-12", mark: "size-10", ring: "size-9" },
  /** A line's worth of space: a price, a short list. */
  small: { box: "py-3", mark: "size-7", ring: "size-6" },
};

/**
 * Every loading state: the MarketWave mark drawing itself and filling, on a loop, with no
 * visible text (screen readers hear "Loading"). It appears only after a short delay, so fast
 * loads never flash it. With reduced motion it is the still mark. On a dealer's own site, which
 * never shows MarketWave's brand, it is a plain ring: inside the site it knows; `neutral` for
 * what loads before the site does.
 */
export function LogoLoader({ className, size = "page", neutral = false }: {
  className?: string;
  size?: keyof typeof SIZES;
  neutral?: boolean;
}) {
  const dealerSite = useCustomerSite() !== null || neutral;
  const { box, mark, ring } = SIZES[size];
  return (
    <div role="status" className={cn("grid flex-1 place-items-center", box, className)}>
      <span className={dealerSite ? "loader-in" : "logo-loader"}>
        {dealerSite ? (
          <span aria-hidden className={cn("block rounded-full border-2 border-muted-foreground/25 border-t-muted-foreground motion-safe:animate-spin", ring)} />
        ) : (
          <svg viewBox={MARK_VIEW_BOX} className={cn("overflow-visible text-brand", mark)} aria-hidden>
            <path d={MARK_PATH} pathLength={1} />
          </svg>
        )}
      </span>
      <span className="sr-only">Loading</span>
    </div>
  );
}
