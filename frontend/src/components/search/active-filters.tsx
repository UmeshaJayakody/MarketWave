import { XIcon } from "lucide-react";
import Link from "next/link";
import { formatMileage, formatPriceShort, label } from "@/lib/listings/format";
import { fromUrlEnum, placeName } from "@/lib/listings/filters";
import type { Taxonomy } from "@/lib/listings/types";
import type { Facets } from "@/lib/search/types";

/** Removing a filter also removes what depends on it. */
const REMOVES: Record<string, string[]> = {
  brand: ["brand", "model"],
  category: ["category", "body"],
  near: ["near", "radiusKm"],
  lat: ["lat", "lng", "radiusKm"],
  priceMin: ["priceMin", "priceMax"],
  yearMin: ["yearMin", "yearMax"],
};

/** The filters in effect as chips; each links to the same search without it. */
export function ActiveFilters({ params, taxonomy, facets }: { params: Record<string, string>; taxonomy: Taxonomy; facets: Facets | null }) {
  const range = (min?: string, max?: string, format: (v: number) => string = String) =>
    min && max ? `${format(Number(min))} – ${format(Number(max))}` : min ? `From ${format(Number(min))}` : `Up to ${format(Number(max))}`;
  const price = (value: number) => formatPriceShort(value, "LKR");

  const chips: { key: string; text: string }[] = [];
  const add = (key: string, text: string | undefined | null) => {
    if (text) chips.push({ key, text });
  };
  if (params.q) add("q", `“${params.q}”`);
  if (params.near) add("near", `Within ${params.radiusKm ?? 25} km of ${placeName(params.near)}`);
  if (params.lat) add("lat", `Within ${params.radiusKm ?? 25} km of you`);
  if (params.city) add("city", params.city);
  if (params.category) add("category", taxonomy.categories.find((c) => c.slug === params.category)?.name ?? params.category);
  if (params.brand) add("brand", taxonomy.brands.find((b) => b.slug === params.brand)?.name ?? placeName(params.brand));
  if (params.model) add("model", facets?.model.find((m) => m.value === params.model)?.label ?? placeName(params.model));
  if (params.body) add("body", taxonomy.bodyTypes.find((b) => b.slug === params.body)?.name ?? params.body);
  if (params.priceMin || params.priceMax) add(params.priceMin ? "priceMin" : "priceMax", range(params.priceMin, params.priceMax, price));
  if (params.yearMin || params.yearMax) add(params.yearMin ? "yearMin" : "yearMax", range(params.yearMin, params.yearMax));
  if (params.mileageMax) add("mileageMax", `Under ${formatMileage(Number(params.mileageMax))}`);
  for (const key of ["fuel", "transmission", "condition"]) if (params[key]) add(key, label(fromUrlEnum(params[key])));

  if (chips.length === 0) return null;

  const without = (key: string) => {
    const next = new URLSearchParams(params);
    for (const removed of REMOVES[key] ?? [key]) next.delete(removed);
    next.delete("match");
    return next.size ? `/vehicles?${next}` : "/vehicles";
  };

  return (
    <ul className="flex flex-wrap gap-2" aria-label="Active filters">
      {chips.map((chip) => (
        <li key={chip.key}>
          <Link
            href={without(chip.key)}
            scroll={false}
            className="flex items-center gap-1 rounded-full border bg-card px-3 py-1 text-xs font-medium transition hover:border-destructive/40 hover:bg-destructive/5"
            aria-label={`Remove filter: ${chip.text}`}
          >
            {chip.text}
            <XIcon className="size-3.5 text-muted-foreground" />
          </Link>
        </li>
      ))}
    </ul>
  );
}
