import { TrendingDownIcon, TrendingUpIcon, ScaleIcon } from "lucide-react";
import { listedFor } from "@/lib/listings/format";
import type { AdPriceInsight } from "@/lib/search/types";
import { cn } from "@/lib/utils";

const VERDICT = {
  BELOW: { icon: TrendingDownIcon, tone: "border-l-success bg-success/[0.08] [&_b]:text-success", text: (p: number) => `Good price: ${-p}% below similar ads` },
  FAIR: { icon: ScaleIcon, tone: "border-l-foreground/40 bg-foreground/[0.04]", text: () => "Fair price for similar ads" },
  ABOVE: { icon: TrendingUpIcon, tone: "border-l-warning bg-warning/[0.1]", text: (p: number) => `${p}% above similar ads` },
} as const;

/** How the asking price compares with similar live ads (search-service's estimate). */
export function PriceInsight({ insight }: { insight: AdPriceInsight }) {
  const verdict = VERDICT[insight.verdict];
  const Icon = verdict.icon;
  const { estimate } = insight;
  return (
    <div className={cn("flex flex-col gap-1 border-l-[3px] px-3.5 py-3 text-[0.8125rem]", verdict.tone)}>
      <b className="flex items-center gap-1.5 font-semibold">
        <Icon className="size-4" /> {verdict.text(insight.differencePercent)}
      </b>
      <span className="text-xs text-muted-foreground">
        {listedFor(estimate.low, estimate.high, estimate.currency)}, from {estimate.basis}.
      </span>
    </div>
  );
}
