import { GitCompareArrowsIcon, MousePointerClickIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { AssistantLogo } from "@/components/assistant/assistant-logo";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { PageHeader, SectionHeading } from "@/components/ui/headings";
import { compareHref } from "@/lib/compare/paths";
import { getPopularComparisons } from "@/lib/compare/server";
import type { PopularSide } from "@/lib/compare/types";
import { formatPrice } from "@/lib/listings/format";

export const metadata: Metadata = {
  title: "Compare vehicles",
  description: "Put two vehicles listed on MarketWave side by side: the facts from both ads, what sets them apart, "
    + "MarketWave's price check, and an AI write-up of which is the better buy.",
  alternates: { canonical: "/compare" },
};

const STEPS = [
  { icon: MousePointerClickIcon, title: "Press Compare on two ads", body: "On any vehicle in the search or on its page. They wait in the compare tray at the bottom of the screen." },
  { icon: GitCompareArrowsIcon, title: "See them side by side", body: "Every fact from both ads, row by row, with the better side marked, and how each price compares with similar ads." },
  { icon: null, title: "Read which to buy", body: "An AI write-up from the two ads' facts: who each suits, strengths, weak points and what to check. No made-up numbers." },
];

export default function CompareIndexPage() {
  return (
    <>
      <PageHeader eyebrow="Compare" title="Two vehicles, side by side."
        description="Comparing is free and needs no account. Both must be the same kind: a car with a car, a bike with a bike."
        actions={<Button asChild size="lg"><Link href="/vehicles">Find vehicles to compare</Link></Button>} />
      <Container className="flex flex-col gap-16 pt-10 pb-16 sm:gap-20 sm:pt-14 sm:pb-24">
        <ol className="grid gap-px border bg-border md:grid-cols-3">
          {STEPS.map(({ icon: Icon, title, body }, index) => (
            <li key={title} className="flex gap-4 bg-background p-6">
              <span className="font-mono text-xs text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
              <div className="flex flex-col gap-2">
                <h2 className="flex items-center gap-2 text-lg font-semibold tracking-tight">{Icon ? <Icon aria-hidden className="size-4 text-muted-foreground" /> : <AssistantLogo size={20} />} {title}</h2>
                <p className="text-sm text-muted-foreground">{body}</p>
              </div>
            </li>
          ))}
        </ol>
        <section aria-labelledby="popular" className="flex flex-col gap-6">
          <SectionHeading id="popular" eyebrow="Popular" title="What people compare" />
          <Suspense fallback={<LogoLoader size="section" />}>
            <Popular />
          </Suspense>
        </section>
      </Container>
    </>
  );
}

async function Popular() {
  const popular = await getPopularComparisons(6);
  if (popular.length === 0) {
    return <p className="text-muted-foreground">Comparisons people read most show here. Start one: press Compare on two vehicles.</p>;
  }
  return (
    <ul aria-label="Popular comparisons" className="grid gap-4 md:grid-cols-2">
      {popular.map(({ left, right }) => (
        <li key={`${left.slug}-${right.slug}`}>
          <Link href={compareHref(left.slug, right.slug)} className="group flex items-center gap-3 border bg-card p-3 transition-colors hover:border-foreground">
            <Side side={left} />
            <span className="caps shrink-0 text-xs text-muted-foreground">vs</span>
            <Side side={right} />
          </Link>
        </li>
      ))}
    </ul>
  );
}

function Side({ side }: { side: PopularSide }) {
  return (
    <span className="flex min-w-0 flex-1 flex-col gap-1.5">
      <span className="relative block aspect-[4/3] overflow-hidden bg-subtle">
        {side.imageUrl && <Image src={side.imageUrl} alt="" fill unoptimized sizes="(min-width: 768px) 20vw, 40vw" className="object-cover" />}
      </span>
      <span className="line-clamp-2 text-sm font-semibold">{side.title}</span>
      {side.price != null && side.currency && <span className="text-xs text-muted-foreground tabular-nums">{formatPrice(side.price, side.currency)}</span>}
    </span>
  );
}
