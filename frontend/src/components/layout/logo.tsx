import Link from "next/link";
import { cn } from "@/lib/utils";

export function Logo({ className }: { className?: string }) {
  return (
    <Link href="/" className={cn("flex items-center gap-2 font-semibold tracking-tight", className)}>
      <svg viewBox="0 0 32 32" className="size-8" aria-hidden>
        <rect width="32" height="32" rx="9" className="fill-primary" />
        <path
          d="M5 19c3-4 5.5-4 8.5 0s5.5 4 8.5 0 5-4 5-4"
          fill="none"
          strokeWidth="2.6"
          strokeLinecap="round"
          className="stroke-primary-foreground"
        />
        <circle cx="24" cy="11" r="2.4" className="fill-accent" />
      </svg>
      <span className="text-lg">
        Market<span className="text-primary">Wave</span>
      </span>
    </Link>
  );
}
