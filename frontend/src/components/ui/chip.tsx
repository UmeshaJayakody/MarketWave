import { cva, type VariantProps } from "class-variance-authority";
import { XIcon } from "lucide-react";
import { Slot } from "radix-ui";
import type { ComponentProps, ReactNode } from "react";
import { cn } from "@/lib/utils";

const chipVariants = cva(
  "inline-flex h-8 shrink-0 items-center gap-1.5 rounded-pill border px-3 text-[0.8125rem] font-medium whitespace-nowrap transition-colors [&_svg]:size-3.5 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        // A label: a feature, a make a dealer sells.
        tag: "border-transparent bg-muted text-foreground",
        // One of several choices (a button or link): selected is aria-pressed or aria-current.
        choice:
          "border-border-strong text-foreground hover:border-foreground aria-pressed:border-primary aria-pressed:bg-primary/[0.06] aria-pressed:text-primary aria-[current=page]:border-primary aria-[current=page]:bg-primary/[0.06] aria-[current=page]:text-primary",
        // An applied filter that can be removed.
        filter: "border-foreground/20 bg-subtle text-foreground hover:border-foreground",
      },
    },
    defaultVariants: { variant: "tag" },
  },
);

/** A small pill. Renders a span; with asChild, the child (a button or link) gets the look. */
export function Chip({
  className,
  variant,
  asChild,
  ...props
}: ComponentProps<"span"> & VariantProps<typeof chipVariants> & { asChild?: boolean }) {
  const Component = asChild ? Slot.Root : "span";
  return <Component data-slot="chip" className={cn(chipVariants({ variant }), className)} {...props} />;
}

/** The remove mark inside a filter chip (the chip's link or button says what it removes). */
export function ChipRemove() {
  return <XIcon aria-hidden className="-mr-1 text-muted-foreground" />;
}

/** A row of chips that wraps; labelled when the chips are choices. */
export function ChipGroup({ label, className, children }: { label?: string; className?: string; children: ReactNode }) {
  return (
    <div role={label ? "group" : undefined} aria-label={label} className={cn("flex flex-wrap items-center gap-2", className)}>
      {children}
    </div>
  );
}
