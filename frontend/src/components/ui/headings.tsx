import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** A section's eyebrow and big title, with an optional note or link on the right on wide screens. */
export function SectionHeading({
  id,
  eyebrow,
  title,
  aside,
  compact,
  className,
}: {
  id?: string;
  eyebrow: ReactNode;
  title: ReactNode;
  aside?: ReactNode;
  /** A smaller title, for sections lower on a page (more from this dealer, similar vehicles). */
  compact?: boolean;
  className?: string;
}) {
  return (
    <div className={cn("grid gap-5 md:grid-cols-[1.3fr_1fr] md:items-end", compact ? "mb-6" : "mb-8 md:mb-12", className)}>
      <div className={cn("flex flex-col", compact ? "gap-2.5" : "gap-3.5")}>
        <p className="eyebrow">{eyebrow}</p>
        <h2 id={id} className={compact ? "text-[clamp(1.4rem,1.1rem+1.2vw,2.1rem)] leading-[1.05] font-bold tracking-[-0.03em]" : "title"}>{title}</h2>
      </div>
      {aside && <div className="text-muted-foreground md:max-w-md md:justify-self-end">{aside}</div>}
    </div>
  );
}

/** The top of a page: eyebrow, big heading, what the page is for, and its main actions. */
export function PageHeader({
  eyebrow,
  title,
  description,
  actions,
  className,
}: {
  eyebrow?: ReactNode;
  title: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("flex flex-wrap items-end justify-between gap-x-6 gap-y-4 border-b pb-6", className)}>
      <div className="flex max-w-3xl min-w-0 flex-col gap-3">
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h1 className="text-[clamp(2rem,1.4rem+2.4vw,3.25rem)] leading-none font-bold tracking-[-0.045em] text-balance">{title}</h1>
        {description && <p className="max-w-2xl text-muted-foreground text-pretty">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

/** A smaller heading inside a page: a section of a dashboard or a list. */
export function BlockHeading({ id, title, description, actions }: {
  id?: string;
  title: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
}) {
  return (
    <div className="flex flex-wrap items-end justify-between gap-3">
      <div className="flex min-w-0 flex-col gap-1">
        <h2 id={id} className="text-2xl leading-tight font-bold tracking-[-0.03em]">{title}</h2>
        {description && <p className="text-sm text-muted-foreground">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}
