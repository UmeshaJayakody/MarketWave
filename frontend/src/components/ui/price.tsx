import { formatPrice } from "@/lib/listings/format";
import { cn } from "@/lib/utils";

const SIZES = {
  sm: "text-sm font-semibold",
  md: "text-base font-bold",
  lg: "text-2xl font-bold tracking-[-0.03em]",
  xl: "text-[2.25rem] leading-none font-bold tracking-[-0.04em]",
};

/**
 * A price, always in the text colour (orange is for actions, not reading) with figures that
 * line up in lists.
 */
export function Price({
  amount,
  currency,
  size = "md",
  className,
}: {
  amount: number;
  currency: string;
  size?: keyof typeof SIZES;
  className?: string;
}) {
  return <span className={cn("text-foreground tabular-nums", SIZES[size], className)}>{formatPrice(amount, currency)}</span>;
}
