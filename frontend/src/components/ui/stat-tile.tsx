import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** A number on a dashboard: what it counts, the figure, and where to see the items. */
export function StatTile({
  label,
  value,
  hint,
  icon,
  href,
  className,
}: {
  label: ReactNode;
  value: ReactNode;
  hint?: ReactNode;
  icon?: ReactNode;
  href?: string;
  className?: string;
}) {
  const body = (
    <>
      <span className="flex items-center justify-between gap-2 text-sm text-muted-foreground">
        {label}
        {icon && <span aria-hidden className="text-muted-foreground [&_svg]:size-4">{icon}</span>}
      </span>
      <span className="font-mono text-[1.75rem] leading-none font-semibold tracking-tight tabular-nums">{value}</span>
      {(hint || href) && (
        <span className="mt-auto flex items-center gap-1 text-xs text-muted-foreground">
          {hint}
          {href && <ArrowRightIcon aria-hidden className="ml-auto size-3.5 transition-transform group-hover:translate-x-0.5 group-hover:text-primary" />}
        </span>
      )}
    </>
  );
  const frame = "flex min-h-28 flex-col gap-3 rounded-xl border bg-card p-4";
  return href ? (
    <Link href={href} className={cn("group transition-colors hover:border-foreground/40", frame, className)}>{body}</Link>
  ) : (
    <div className={cn(frame, className)}>{body}</div>
  );
}
