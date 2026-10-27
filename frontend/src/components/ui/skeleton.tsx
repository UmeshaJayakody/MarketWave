import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

/** Placeholder shown in Suspense fallbacks while data streams in. */
export function Skeleton({ className, ...props }: ComponentProps<"div">) {
  return <div data-slot="skeleton" aria-hidden className={cn("animate-pulse rounded-md bg-muted", className)} {...props} />;
}
