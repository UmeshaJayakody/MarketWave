import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import { Container } from "@/components/ui/container";
import { Skeleton } from "@/components/ui/skeleton";
import { getLatest } from "@/lib/listings/server";
import { AdCard } from "./ad-card";

export async function LatestAds() {
  const ads = await getLatest(8);
  if (ads.length === 0) return null;

  return (
    <section aria-labelledby="latest-heading">
      <Container className="flex flex-col gap-6 py-14">
        <div className="flex items-end justify-between gap-4">
          <h2 id="latest-heading" className="text-2xl font-bold tracking-tight sm:text-3xl">Latest vehicles</h2>
          <Link href="/vehicles" className="flex items-center gap-1 text-sm font-medium text-primary hover:underline">
            See all <ArrowRightIcon className="size-4" />
          </Link>
        </div>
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
    <Container className="grid grid-cols-1 gap-4 py-14 sm:grid-cols-2 lg:grid-cols-4" aria-busy>
      {Array.from({ length: 4 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] rounded-xl" />)}
    </Container>
  );
}
