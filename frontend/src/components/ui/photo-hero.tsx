import Image from "next/image";
import type { ReactNode } from "react";
import { Container } from "@/components/ui/container";
import { cn } from "@/lib/utils";

/**
 * A page's photo header (dealers, the station finders): night in both themes, like every photo
 * band. Below lg the photo sits above the words; from lg up it fills the header and the words
 * sit on its darkened side (`side`), clear of its subject.
 */
export function PhotoHero({ id, image, alt, focus, side, eyebrow, title, lead, figures, actions, compact }: {
  id: string;
  image: string;
  alt: string;
  /** The photo's `object-position`, so narrow crops keep its subject. */
  focus: string;
  /** Where the words go; the photo's subject is on the other side. */
  side: "left" | "right";
  /** Above the title: an eyebrow or a breadcrumb. */
  eyebrow: ReactNode;
  title: ReactNode;
  lead: ReactNode;
  figures?: ReactNode;
  actions: ReactNode;
  /** A shorter header, for a page whose content should start sooner (a directory). */
  compact?: boolean;
}) {
  return (
    <section aria-labelledby={id} className="night relative isolate overflow-hidden">
      <div className="relative aspect-[16/10] w-full sm:aspect-[2/1] lg:absolute lg:inset-0 lg:-z-20 lg:aspect-auto">
        <Image src={image} alt={alt} fill preload sizes="100vw" className="object-cover" style={{ objectPosition: focus }} />
        <div aria-hidden className="absolute inset-x-0 bottom-0 h-1/3 bg-gradient-to-t from-[var(--night)] to-transparent lg:hidden" />
      </div>
      <div aria-hidden className={cn("absolute inset-0 -z-10 hidden lg:block",
        side === "left"
          ? "bg-[linear-gradient(90deg,rgb(6_6_7/0.94)_0%,rgb(6_6_7/0.82)_44%,rgb(6_6_7/0.2)_70%,rgb(6_6_7/0)_100%)]"
          : "bg-[linear-gradient(270deg,rgb(6_6_7/0.94)_0%,rgb(6_6_7/0.82)_44%,rgb(6_6_7/0.2)_70%,rgb(6_6_7/0)_100%)]")} />
      <Container className={cn("flex py-10 sm:py-14 lg:items-center", compact ? "lg:min-h-[440px] lg:py-16" : "lg:min-h-[560px] lg:py-20")}>
        <div className={cn("flex w-full max-w-xl flex-col", side === "right" && "lg:ml-auto")}>
          {eyebrow}
          <h1 id={id} className="display mt-3">{title}</h1>
          <p className="mt-5 text-night-subtle">{lead}</p>
          {figures}
          <div className="mt-8 flex flex-wrap gap-3">{actions}</div>
        </div>
      </Container>
    </section>
  );
}

export type Figure = { value: string | number | null | undefined; label: string };

/**
 * A row of figures in mono numerals with ruled dividers; a dash until a value is known. Reads the
 * band's tokens. `small` for narrow places (the home page's stations strip).
 */
export function Figures({ items, small, className = "mt-7" }: { items: Figure[]; small?: boolean; className?: string }) {
  return (
    <dl className={cn("grid border-t",
      items.length === 4 ? "grid-cols-2 sm:grid-cols-4" : items.length === 2 ? "max-w-sm grid-cols-2" : "grid-cols-3", className)}>
      {items.map((item, index) => (
        <div key={item.label}
          // Reversed (the label reads after the number); justify-end keeps the numbers level when a label wraps.
          className={cn("flex flex-col-reverse justify-end gap-0.5 pt-3 pr-4", index > 0 && "border-l pl-4",
            items.length === 4 && index === 2 && "max-sm:border-l-0 max-sm:pl-0")}>
          <dt className="text-xs text-muted-foreground">{item.label}</dt>
          <dd className={cn("font-mono font-semibold tracking-tight whitespace-nowrap tabular-nums",
            small ? "text-xl" : "text-[clamp(1.25rem,1.1rem+0.8vw,1.75rem)]")}>
            {item.value == null ? "–" : typeof item.value === "number" ? item.value.toLocaleString("en") : item.value}
          </dd>
        </div>
      ))}
    </dl>
  );
}
