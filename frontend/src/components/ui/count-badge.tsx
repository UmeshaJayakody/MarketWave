import { cn } from "@/lib/utils";

/** The small orange count on an icon button ("9+" past nine). */
export function CountBadge({ count, className }: { count: number; className?: string }) {
  if (count <= 0) return null;
  return (
    <span
      aria-hidden
      className={cn(
        "absolute top-1 right-1 flex h-4 min-w-4 items-center justify-center rounded-pill bg-brand px-1 text-[10px] font-bold leading-none text-brand-foreground",
        className,
      )}
    >
      {count > 9 ? "9+" : count}
    </span>
  );
}
