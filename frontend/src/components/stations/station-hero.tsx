import Link from "next/link";
import type { ReactNode } from "react";
import { PhotoHero } from "@/components/ui/photo-hero";

/** The photo header of a station finder (EV charging, service and wash), under a "Stations /" breadcrumb. */
export function StationHero({ crumb, ...hero }: {
  id: string;
  image: string;
  alt: string;
  focus: string;
  side: "left" | "right";
  crumb: string;
  title: ReactNode;
  lead: ReactNode;
  figures: ReactNode;
  actions: ReactNode;
}) {
  return (
    <PhotoHero {...hero} eyebrow={
      <nav aria-label="Breadcrumb">
        <ol className="caps flex items-center gap-2 text-night-muted">
          <li><Link href="/stations" className="transition-colors hover:text-night-foreground">Stations</Link></li>
          <li aria-hidden>/</li>
          <li aria-current="page" className="text-brand">{crumb}</li>
        </ol>
      </nav>
    } />
  );
}
