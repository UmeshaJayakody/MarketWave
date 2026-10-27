import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/**
 * Nothing here yet: what would be here, and the one thing to do about it. One look for every
 * empty list (saved ads, my ads, search results, messages...).
 */
export function EmptyState({
  icon,
  title,
  children,
  action,
  className,
}: {
  icon?: ReactNode;
  title: ReactNode;
  children?: ReactNode;
  action?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("flex flex-col items-center gap-3 rounded-xl border border-dashed border-border-strong px-6 py-14 text-center", className)}>
      {icon && <span aria-hidden className="grid size-11 place-items-center rounded-pill bg-muted text-muted-foreground [&_svg]:size-5">{icon}</span>}
      <p className="text-base font-semibold">{title}</p>
      {children && <div className="max-w-sm text-sm text-muted-foreground text-pretty">{children}</div>}
      {action && <div className="mt-2 flex flex-wrap justify-center gap-2">{action}</div>}
    </div>
  );
}

/**
 * An invitation to do something bigger (start selling, open a dealer website): a quiet band
 * with a brand hairline, the pitch on the left and the action on the right.
 */
export function CtaPanel({
  eyebrow,
  title,
  children,
  action,
  className,
}: {
  eyebrow?: ReactNode;
  title: ReactNode;
  children?: ReactNode;
  action: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("hairline-brand flex flex-col gap-5 overflow-hidden rounded-xl border bg-subtle p-6 sm:flex-row sm:items-center sm:justify-between sm:p-7", className)}>
      <div className="flex max-w-xl flex-col gap-1.5">
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <p className="text-lg font-bold tracking-tight">{title}</p>
        {children && <div className="text-sm text-muted-foreground">{children}</div>}
      </div>
      <div className="flex shrink-0 flex-wrap gap-2">{action}</div>
    </div>
  );
}
