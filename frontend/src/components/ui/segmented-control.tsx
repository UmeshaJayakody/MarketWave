"use client";

import Link from "next/link";
import { ToggleGroup } from "radix-ui";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

const FRAME = "inline-flex w-fit items-center gap-0.5 rounded-lg border bg-subtle p-0.5";
const ITEM =
  "inline-flex h-8 items-center justify-center gap-1.5 rounded-md px-3 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground [&_svg]:size-4";
const ON = "bg-background text-foreground shadow-[0_0_0_1px_var(--border-strong)]";
// The same, for Radix's pressed state (written out: Tailwind only sees literal class names).
const PRESSED =
  "data-[state=on]:bg-background data-[state=on]:text-foreground data-[state=on]:shadow-[0_0_0_1px_var(--border-strong)]";

export type Segment<T extends string> = { value: T; label: ReactNode; icon?: ReactNode };

/** One of a few views or modes (Write / Preview): arrow keys move between them. */
export function SegmentedControl<T extends string>({
  label,
  value,
  onValueChange,
  segments,
  className,
}: {
  label: string;
  value: T;
  onValueChange: (value: T) => void;
  segments: Segment<T>[];
  className?: string;
}) {
  return (
    <ToggleGroup.Root type="single" aria-label={label} value={value} className={cn(FRAME, className)}
      // Radix sends "" when the pressed item is pressed again; a segmented control always has one.
      onValueChange={(next) => next && onValueChange(next as T)}>
      {segments.map((segment) => (
        <ToggleGroup.Item key={segment.value} value={segment.value} className={cn(ITEM, PRESSED)}>
          {segment.icon}
          {segment.label}
        </ToggleGroup.Item>
      ))}
    </ToggleGroup.Root>
  );
}

/** The same look for views that are their own addresses (list / map): links, the current one marked. */
export function SegmentedLinks({
  label,
  links,
  className,
}: {
  label: string;
  links: { href: string; label: ReactNode; icon?: ReactNode; current: boolean }[];
  className?: string;
}) {
  return (
    <nav aria-label={label} className={cn(FRAME, className)}>
      {links.map((link) => (
        <Link key={link.href} href={link.href} aria-current={link.current ? "page" : undefined} className={cn(ITEM, link.current && ON)}>
          {link.icon}
          {link.label}
        </Link>
      ))}
    </nav>
  );
}
