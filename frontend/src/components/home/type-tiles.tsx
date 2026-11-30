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
 * One portrait photo per vehicle type, with its number of live ads (null while unknown). Light
 * theme: a white studio shot with the name and count under it, so they never cover the vehicle at
 * any width. Dark theme: the night photo with them over its darkened foot, numbered.
 */
export function TypeTiles({ counts }: { counts: Record<string, number> | null }) {
  return (
    <ul className="grid grid-cols-2 gap-x-2 gap-y-5 sm:grid-cols-4 sm:gap-x-3 sm:gap-y-7 dark:gap-y-2 sm:dark:gap-y-3">
      {VEHICLE_TYPES.map(({ slug, label }, index) => (
        <li key={slug}>
          <Link href={`/vehicles?category=${slug}`}
            className="group relative block text-foreground dark:text-night-foreground">
            <span className="relative block aspect-[4/5] overflow-hidden bg-muted dark:bg-night">
              <Image src={`/images/types/${slug}-on-white.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
                className="object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:hidden" />
              <Image src={`/images/types/${slug}.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
                className="hidden object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:block" />
              <span aria-hidden className="absolute inset-0 hidden dark:block dark:bg-[linear-gradient(0deg,rgb(6_6_7/0.9)_0%,rgb(6_6_7/0.35)_38%,transparent_60%)]" />
            </span>
            <span className="flex flex-col gap-1 px-1 pt-3 pb-2 dark:absolute dark:inset-x-3 dark:bottom-3 dark:p-0 sm:dark:inset-x-4 sm:dark:bottom-4">
              <span className="hidden font-mono text-[0.7rem] tabular-nums dark:inline dark:text-night-muted">{String(index + 1).padStart(2, "0")}</span>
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
