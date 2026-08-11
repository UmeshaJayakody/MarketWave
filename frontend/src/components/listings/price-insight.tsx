import { TrendingDownIcon, TrendingUpIcon, ScaleIcon } from "lucide-react";
import { listedFor } from "@/lib/listings/format";
import type { AdPriceInsight } from "@/lib/search/types";
import { cn } from "@/lib/utils";

const VERDICT = {
  BELOW: { icon: TrendingDownIcon, tone: "text-success", text: (p: number) => `Good price: ${-p}% below similar ads` },
  FAIR: { icon: ScaleIcon, tone: "text-foreground", text: () => "Fair price for similar ads" },
  ABOVE: { icon: TrendingUpIcon, tone: "text-warning", text: (p: number) => `${p}% above similar ads` },
} as const;

/** How the asking price compares with similar live ads (search-service's estimate). */
export function PriceInsight({ insight }: { insight: AdPriceInsight }) {
  const verdict = VERDICT[insight.verdict];
  const Icon = verdict.icon;
  const { estimate } = insight;
  return (
    <div className="flex flex-col gap-0.5 rounded-lg bg-muted/50 px-3 py-2 text-sm">
      <span className={cn("flex items-center gap-1.5 font-medium", verdict.tone)}>
        <Icon className="size-4" /> {verdict.text(insight.differencePercent)}
      </span>
      <span className="text-xs text-muted-foreground">
        {listedFor(estimate.low, estimate.high, estimate.currency)}, from {estimate.basis}.
      </span>
    </div>
  );
}
