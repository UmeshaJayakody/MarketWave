import type { ReactNode } from "react";
import { cn } from "@/lib/utils";
import { Container } from "./container";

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
        <h2 id={id} className={compact ? "heading" : "title"}>{title}</h2>
      </div>
      {aside && <div className="text-muted-foreground md:max-w-md md:justify-self-end">{aside}</div>}
    </div>
  );
}

/**
 * The top of a page: a full-width quiet band with the eyebrow, the page's one heading, what the
 * page is for and its main actions. Render it outside the page's Container; `width` narrows
 * its column to match a narrow page (max-w-4xl).
 */
export function PageHeader({
  eyebrow,
  title,
  description,
  actions,
  back,
  width,
  className,
}: {
  eyebrow?: ReactNode;
  title: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
  /** A BackLink or breadcrumb above the heading. */
  back?: ReactNode;
  width?: string;
  className?: string;
}) {
  return (
    <header className={cn("border-b bg-subtle", className)}>
      <Container className={cn("flex flex-col gap-5 pt-8 pb-8 sm:pt-12 sm:pb-10", width)}>
        {back}
        <div className="flex flex-wrap items-end justify-between gap-x-6 gap-y-4">
          <div className="flex max-w-3xl min-w-0 flex-col gap-3">
            {eyebrow && <p className="eyebrow">{eyebrow}</p>}
            <h1 className="title">{title}</h1>
            {description && <p className="max-w-2xl text-muted-foreground text-pretty">{description}</p>}
          </div>
          {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
        </div>
      </Container>
    </header>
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
        <h2 id={id} className="heading">{title}</h2>
        {description && <p className="text-sm text-muted-foreground">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}
