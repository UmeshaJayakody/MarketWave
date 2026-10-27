import { ArrowLeftIcon } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** "← Back to My ads": where this page sits, for pages one level down. */
export function BackLink({ href, children, className }: { href: string; children: ReactNode; className?: string }) {
  return (
    <Link href={href} className={cn("inline-flex w-fit items-center gap-1.5 text-sm text-muted-foreground transition-colors hover:text-foreground", className)}>
      <ArrowLeftIcon aria-hidden className="size-4" />
      {children}
    </Link>
  );
}
