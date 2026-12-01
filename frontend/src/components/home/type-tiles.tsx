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
 * One studio photo per vehicle type, with its name and number of live ads (null while unknown)
 * under it, so they never cover the vehicle at any width. The photo's background is the page's
 * own colour: white in the light theme, #111214 in the dark, so the vehicle sits on the page.
 */
export function TypeTiles({ counts }: { counts: Record<string, number> | null }) {
  return (
    <ul className="grid grid-cols-2 gap-x-2 gap-y-5 sm:grid-cols-4 sm:gap-x-3 sm:gap-y-7">
      {VEHICLE_TYPES.map(({ slug, label }) => (
        <li key={slug}>
          <Link href={`/vehicles?category=${slug}`} className="group relative block text-foreground">
            <span className="relative block aspect-[4/5] overflow-hidden bg-background">
              <Image src={`/images/types/${slug}-on-white.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
                className="object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:hidden" />
              <Image src={`/images/types/${slug}-on-black.jpg`} alt="" fill sizes="(min-width: 1280px) 300px, (min-width: 640px) 25vw, 50vw"
                className="hidden object-cover transition duration-700 ease-out group-hover:scale-[1.03] dark:block" />
            </span>
            <span className="flex flex-col gap-1 px-1 pt-3 pb-2">
              <span className="text-[clamp(1rem,0.9rem+0.45vw,1.25rem)] leading-tight font-bold tracking-tight">{label}</span>
              <span className="min-h-4 text-xs text-muted-foreground tabular-nums">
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
