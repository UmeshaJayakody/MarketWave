"use client";

import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import { useSyncExternalStore } from "react";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { useLiveAuctions, useNow } from "@/lib/auctions/hooks";
import { FINAL_MINUTES_MS, timeLeft } from "@/lib/auctions/time";
import { formatPrice } from "@/lib/listings/format";
import { cn } from "@/lib/utils";

const noop = () => () => {};

/**
 * The home page's "bidding now" table: the auctions ending soonest. Nothing while none are
 * running. Browser only: countdowns read the clock, which a prerendered page must not.
 */
export function HomeAuctions() {
  const hydrated = useSyncExternalStore(noop, () => true, () => false);
  return hydrated ? <AuctionsTable /> : null;
}

function AuctionsTable() {
  const { data } = useLiveAuctions();
  const now = useNow();
  const running = (data ?? []).filter((auction) => Date.parse(auction.endsAt) > now).slice(0, 5);
  if (running.length === 0) return null;

  return (
    <section aria-labelledby="auctions-title" className="border-y bg-subtle py-16 sm:py-24">
      <Container>
        <SectionHeading id="auctions-title" eyebrow="Live auctions" title="Bidding now"
          aside={<Link href="/auctions" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">All auctions <ArrowRightIcon className="size-4" /></Link>} />
        <div className="overflow-x-auto">
          <table className="w-full min-w-[560px] border-collapse text-[0.9375rem] tabular-nums">
            <thead>
              <tr className="caps text-left text-muted-foreground">
                <th scope="col" className="pr-4 pb-3.5 font-bold">Vehicle</th>
                <th scope="col" className="pr-4 pb-3.5 font-bold">Bids</th>
                <th scope="col" className="pr-4 pb-3.5 font-bold">Highest bid</th>
                <th scope="col" className="pb-3.5 font-bold">Ends in</th>
              </tr>
            </thead>
            <tbody>
              {running.map((auction) => {
                const final = Date.parse(auction.endsAt) - now < FINAL_MINUTES_MS;
                return (
                  <tr key={auction.id} className="border-t last:border-b">
                    <td className="py-4 pr-4 font-semibold">
                      <Link href={`/ads/${auction.slug}`} className="hover:text-primary">{auction.title}</Link>
                    </td>
                    <td className="py-4 pr-4 text-muted-foreground">{auction.bidCount}</td>
                    <td className="py-4 pr-4 font-bold">{formatPrice(auction.currentPrice ?? auction.startPrice, auction.currency)}</td>
                    <td className="py-4">
                      <span className={cn("inline-flex items-center gap-2", final && "text-primary")}>
                        <span aria-hidden className="size-[7px] rounded-full bg-brand" />
                        {timeLeft(auction.endsAt, now)}
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </Container>
    </section>
  );
}
