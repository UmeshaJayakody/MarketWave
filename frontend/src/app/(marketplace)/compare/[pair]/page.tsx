import { GitCompareArrowsIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { CompareView } from "@/components/compare/compare-view";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { shortName } from "@/lib/compare/format";
import { parsePair } from "@/lib/compare/paths";
import { getComparison } from "@/lib/compare/server";

export async function generateMetadata({ params }: PageProps<"/compare/[pair]">): Promise<Metadata> {
  const pair = parsePair((await params).pair);
  const result = pair ? await getComparison(pair.left, pair.right) : null;
  if (!result?.comparison) return { title: "Compare vehicles", robots: { index: false } };
  const { left, right } = result.comparison;
  const title = `${shortName(left)} vs ${shortName(right)}`;
  return {
    title: `${title}: which to buy`,
    description: `${left.title} and ${right.title} side by side: prices, years, mileage, features and MarketWave's price check, with an AI write-up of which is the better buy.`,
    alternates: { canonical: `/compare/${left.slug}-vs-${right.slug}` },
  };
}

/** Two listed vehicles side by side, read on each request (the facts are always live). */
export default function ComparePage(props: PageProps<"/compare/[pair]">) {
  return (
    <Container className="pt-6 pb-16 sm:pt-10">
      <Suspense fallback={<LogoLoader className="h-[70vh]" />}>
        <Pair params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Pair({ params }: Pick<PageProps<"/compare/[pair]">, "params">) {
  const pair = parsePair((await params).pair);
  const result = pair ? await getComparison(pair.left, pair.right) : { problem: "NOT_FOUND" as const };
  if (result.comparison) return <CompareView comparison={result.comparison} />;
  const [title, text] = result.problem === "DIFFERENT_TYPES"
    ? ["Two different kinds of vehicle", "Compare a car with a car, a bike with a bike. Choose two of the same kind."]
    : result.problem === "SAME_AD"
      ? ["That's the same vehicle twice", "Choose two different vehicles to compare."]
      : ["Comparison not found", "One of these vehicles isn't on MarketWave any more, or the link has a typo."];
  return (
    <EmptyState icon={<GitCompareArrowsIcon />} title={title}
      action={<Button asChild variant="outline"><Link href="/vehicles">Find vehicles to compare</Link></Button>}>
      {text}
    </EmptyState>
  );
}
