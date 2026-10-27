import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import { AdCard } from "@/components/listings/ad-card";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { toAdCard } from "@/lib/search/params";
import { searchAds } from "@/lib/search/server";

/** Dealers' vehicles on their way, for the home page; nothing at all while there are none. */
export async function ComingSoon() {
  const { items } = await searchAds({ availability: "PRE_ORDER" }, 4);
  if (items.length === 0) return null;

  return (
    <section aria-labelledby="coming-soon-heading" className="border-y bg-subtle py-16 sm:py-24">
      <Container>
        <SectionHeading id="coming-soon-heading" eyebrow="Coming soon: dealers' vehicles on their way" title="Pre-order before it lands"
          aside={<Link href="/vehicles?availability=pre-order" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">All pre-orders <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {items.map((hit) => (
            <li key={hit.id}><AdCard ad={toAdCard(hit)} className="h-full" /></li>
          ))}
        </ul>
      </Container>
    </section>
  );
}
