import Image from "next/image";
import Link from "next/link";

export const VEHICLE_TYPES = [
  { slug: "cars", label: "Cars" },
  { slug: "suvs", label: "SUVs & Jeeps" },
  { slug: "vans", label: "Vans" },
  { slug: "pickups", label: "Cabs & pickups" },
  { slug: "motorcycles", label: "Motorcycles" },
  { slug: "three-wheelers", label: "Three-wheelers" },
  { slug: "lorries", label: "Lorries & trucks" },
  { slug: "buses", label: "Buses" },
];

/**
 * One portrait photo per vehicle type, with its number of live ads (null while unknown): a white
 * studio shot in the light theme, the night photo in the dark.
 */
export function TypeTiles({ counts }: { counts: Record<string, number> | null }) {
  return (
    <ul className="grid grid-cols-2 gap-2 sm:grid-cols-4 sm:gap-3">
      {VEHICLE_TYPES.map(({ slug, label }, index) => (
        <li key={slug}>
          <Link href={`/vehicles?category=${slug}`}
            className="group relative block aspect-[4/5] overflow-hidden bg-muted text-foreground dark:bg-night dark:text-night-foreground">
            <Image src={`/images/types/${slug}-studio.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
              className="object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:hidden" />
            <Image src={`/images/types/${slug}.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
              className="hidden object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:block" />
            <span aria-hidden className="absolute inset-0 bg-[linear-gradient(0deg,rgb(255_255_255/0.92)_0%,rgb(255_255_255/0.7)_15%,transparent_30%)] dark:bg-[linear-gradient(0deg,rgb(6_6_7/0.9)_0%,rgb(6_6_7/0.35)_38%,transparent_60%)]" />
            <span className="absolute inset-x-3 bottom-3 flex flex-col gap-1 sm:inset-x-4 sm:bottom-4">
              <span className="font-mono text-[0.7rem] text-muted-foreground tabular-nums dark:text-night-muted">{String(index + 1).padStart(2, "0")}</span>
              <span className="text-[clamp(1rem,0.9rem+0.45vw,1.25rem)] leading-tight font-bold tracking-tight">{label}</span>
              <span className="min-h-4 text-xs text-muted-foreground tabular-nums dark:text-night-subtle">
                {counts ? `${(counts[slug] ?? 0).toLocaleString("en")} ads` : null}
              </span>
            </span>
            <span aria-hidden
              className="absolute inset-x-0 bottom-0 h-0.5 origin-left scale-x-0 bg-brand transition-transform duration-500 group-hover:scale-x-100" />
          </Link>
        </li>
      ))}
    </ul>
  );
}
