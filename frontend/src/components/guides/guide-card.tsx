import { BookOpenIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { categoryLabel, type GuideSummary } from "@/lib/guides/types";
import { cn } from "@/lib/utils";

const DATE = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", timeZone: "Asia/Colombo" });

export const formatGuideDate = (iso: string) => DATE.format(new Date(iso));

/** An article in a list: cover, category, title, excerpt, reading time and date. */
export function GuideCard({ guide, large, className }: { guide: GuideSummary; large?: boolean; className?: string }) {
  return (
    <article className={cn("group relative flex flex-col gap-4", className)}>
      <div className={cn("relative overflow-hidden bg-subtle", large ? "aspect-[16/9]" : "aspect-[3/2]")}>
        {guide.coverUrl ? (
          <Image src={guide.coverUrl} alt="" fill unoptimized sizes={large ? "(min-width: 1024px) 60vw, 100vw" : "(min-width: 768px) 33vw, 100vw"}
            className="object-cover transition duration-700 ease-out group-hover:scale-[1.03]" />
        ) : (
          <div className="grid size-full place-items-center text-muted-foreground"><BookOpenIcon className="size-8" /></div>
        )}
      </div>
      <div className="flex flex-col gap-2">
        <p className="eyebrow">{categoryLabel(guide.category)}</p>
        <h3 className={cn("leading-tight font-bold tracking-[-0.02em] text-balance", large ? "heading" : "text-lg")}>
          <Link href={`/guides/${guide.slug}`} className="after:absolute after:inset-0 group-hover:text-primary">
            {guide.title}
          </Link>
        </h3>
        {guide.excerpt && <p className="line-clamp-2 text-sm text-muted-foreground">{guide.excerpt}</p>}
        <p className="font-mono text-xs text-muted-foreground tabular-nums">
          {guide.readingMinutes} min read <span aria-hidden>·</span> <time dateTime={guide.publishedAt}>{formatGuideDate(guide.publishedAt)}</time>
        </p>
      </div>
    </article>
  );
}
