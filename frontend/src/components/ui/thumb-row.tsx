import { ImageIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/**
 * A row in a list of things with a photo (my ads, offers, reservations): the photo, a title
 * that links, details under it, and actions at the end (under the details on phones).
 */
export function ThumbRow({
  image,
  title,
  href,
  meta,
  aside,
  actions,
  className,
}: {
  image: string | null | undefined;
  title: ReactNode;
  href?: string;
  meta?: ReactNode;
  /** Price or status, top right. */
  aside?: ReactNode;
  actions?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("grid grid-cols-[96px_1fr] gap-x-4 gap-y-3 py-4 sm:grid-cols-[120px_1fr_auto] sm:items-center", className)}>
      <div className="relative aspect-[4/3] overflow-hidden rounded-md bg-subtle">
        {image ? (
          <Image src={image} alt="" fill unoptimized sizes="120px" className="object-cover" />
        ) : (
          <span className="grid size-full place-items-center text-muted-foreground"><ImageIcon className="size-5" /></span>
        )}
      </div>
      <div className="flex min-w-0 flex-col gap-1">
        <div className="flex items-start justify-between gap-3">
          <p className="min-w-0 truncate font-semibold">
            {href ? <Link href={href} className="hover:text-primary">{title}</Link> : title}
          </p>
          {aside && <div className="shrink-0">{aside}</div>}
        </div>
        {meta && <div className="text-sm text-muted-foreground">{meta}</div>}
      </div>
      {actions && <div className="col-span-2 flex flex-wrap gap-2 sm:col-span-1 sm:justify-end">{actions}</div>}
    </div>
  );
}
