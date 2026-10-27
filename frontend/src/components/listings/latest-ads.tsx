import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { Skeleton } from "@/components/ui/skeleton";
import { getLatest } from "@/lib/listings/server";
import { AdCard } from "./ad-card";

export async function LatestAds() {
  const ads = await getLatest(8);
  if (ads.length === 0) return null;

  return (
    <section aria-labelledby="latest-heading" className="pb-16 sm:pb-24">
      <Container>
        <SectionHeading id="latest-heading" eyebrow="Just listed" title="Fresh on MarketWave"
          aside={<Link href="/vehicles" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">View all vehicles <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {ads.map((ad) => (
            <li key={ad.id}><AdCard ad={ad} className="h-full" /></li>
          ))}
        </ul>
      </Container>
    </section>
  );
}

export function LatestAdsSkeleton() {
  return (
    <Container className="grid grid-cols-1 gap-4 pb-16 sm:grid-cols-2 sm:pb-24 lg:grid-cols-4" aria-busy>
      {Array.from({ length: 4 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] rounded-xl" />)}
    </Container>
  );
}
