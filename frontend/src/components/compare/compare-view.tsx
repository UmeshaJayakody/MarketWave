import { CarFrontIcon, CheckIcon, LineChartIcon, StoreIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { AdCard } from "@/components/listings/ad-card";
import { PriceInsight } from "@/components/listings/price-insight";
import { StatusBadge } from "@/components/ui/status-badge";
import { differencePhrase, featureName, shortName } from "@/lib/compare/format";
import { compareHref } from "@/lib/compare/paths";
import type { CompareFacts, Comparison, Fact } from "@/lib/compare/types";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import { toAdCard } from "@/lib/search/params";
import { cn } from "@/lib/utils";
import { WriteUpPanel } from "./write-up-panel";

interface Row {
  label: string;
  /** The difference that decides which side is highlighted. */
  fact?: Fact;
  value: (facts: CompareFacts) => ReactNode;
}

const ROWS: Row[] = [
  {
    label: "Price", fact: "price",
    value: (f) => f.price == null || !f.currency ? "–" : <>{formatPrice(f.price, f.currency)}{f.negotiable && <span className="text-xs font-normal text-muted-foreground"> negotiable</span>}</>,
  },
  { label: "Price check", value: (f) => (f.insight ? <PriceInsight insight={f.insight} /> : <span className="text-muted-foreground">No estimate yet</span>) },
  { label: "Year", fact: "year", value: (f) => f.year },
  { label: "First registered", value: (f) => f.registrationYear ?? "–" },
  { label: "Mileage", fact: "mileage", value: (f) => formatMileage(f.mileageKm) ?? "–" },
  { label: "Condition", fact: "condition", value: (f) => label(f.condition) ?? "–" },
  { label: "Fuel", value: (f) => label(f.fuelType) ?? "–" },
  { label: "Gearbox", value: (f) => label(f.transmission) ?? "–" },
  { label: "Engine", fact: "engine", value: (f) => (f.engineCc ? `${f.engineCc.toLocaleString("en")} cc` : "–") },
  { label: "Body", value: (f) => f.bodyType ?? "–" },
  { label: "Colour", value: (f) => f.color ?? "–" },
  {
    label: "Features", fact: "features",
    value: (f) => (f.features.length === 0 ? "–" : (
      <ul className="flex flex-col gap-0.5">{f.features.map((feature) => <li key={feature}>{featureName(feature)}</li>)}</ul>
    )),
  },
  { label: "Location", value: (f) => f.city ?? "–" },
  { label: "Seller", value: (f) => (f.dealer ? "Dealer" : "Private seller") },
];

/**
 * Two vehicles side by side: what each is, the facts row by row with the better side marked,
 * what sets them apart, the AI write-up, and others like one that's no longer for sale.
 */
export function CompareView({ comparison }: { comparison: Comparison }) {
  const { left, right, differences, writeUp, alternatives } = comparison;
  const better = (fact?: Fact) => differences.find((difference) => difference.fact === fact)?.better ?? null;
  const gone = !left.live ? left : !right.live ? right : null;
  const stays = gone === left ? right : left;

  return (
    <div className="flex flex-col gap-10">
      <header className="flex flex-col gap-2">
        <p className="eyebrow">Compare</p>
        <h1 className="title">{shortName(left)} <span className="text-muted-foreground">vs</span> {shortName(right)}</h1>
        <p className="max-w-2xl text-muted-foreground">Side by side from the two ads, read just now. The better side of each fact is marked.</p>
      </header>

      <div className="grid grid-cols-2 gap-3 sm:gap-6">
        <VehicleHead facts={left} />
        <VehicleHead facts={right} />
      </div>

      {differences.length > 0 && (
        <section aria-labelledby="apart" className="flex flex-col gap-4">
          <h2 id="apart" className="heading">What sets them apart</h2>
          <div className="grid grid-cols-2 gap-3 sm:gap-6">
            {(["LEFT", "RIGHT"] as const).map((side) => (
              <ul key={side} aria-label={shortName(side === "LEFT" ? left : right)} className="flex flex-col gap-2">
                {differences.filter((difference) => difference.better === side).map((difference) => (
                  <li key={difference.fact} className="flex items-start gap-2 text-sm font-medium">
                    <CheckIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-success" /> {differencePhrase(difference)}
                  </li>
                ))}
              </ul>
            ))}
          </div>
          {differences.filter((difference) => difference.better == null).map((difference) => (
            <p key={difference.fact} className="text-sm text-muted-foreground">{differencePhrase(difference)}.</p>
          ))}
        </section>
      )}

      <section aria-labelledby="facts" className="flex flex-col gap-4">
        <h2 id="facts" className="heading">The facts</h2>
        <table className="w-full table-fixed border-collapse text-sm">
          <thead className="sr-only">
            <tr><th scope="col">Fact</th><th scope="col">{shortName(left)}</th><th scope="col">{shortName(right)}</th></tr>
          </thead>
          <tbody>
            {ROWS.map((row) => {
              const wins = better(row.fact);
              return (
                <tr key={row.label} className="border-b align-top">
                  <th scope="row" className="w-24 py-3 pr-3 text-left text-xs font-medium text-muted-foreground sm:w-40 sm:text-sm">{row.label}</th>
                  {(["LEFT", "RIGHT"] as const).map((side) => (
                    <td key={side} className={cn("px-2 py-3 tabular-nums", wins === side && "bg-success/10 font-semibold")}>
                      {row.value(side === "LEFT" ? left : right)}
                      {wins === side && <span className="sr-only"> (better)</span>}
                    </td>
                  ))}
                </tr>
              );
            })}
          </tbody>
        </table>
        <p className="flex flex-wrap gap-x-4 gap-y-1 text-sm">
          {[left, right].filter((facts) => facts.live).map((facts) => (
            <Link key={facts.id} href={`/ads/${facts.slug}#price-history`} className="flex items-center gap-1 font-medium text-primary hover:underline">
              <LineChartIcon className="size-4" /> {shortName(facts)}: price history
            </Link>
          ))}
        </p>
      </section>

      <WriteUpPanel left={left} right={right} initial={writeUp} />

      {gone && alternatives.length > 0 && (
        <section aria-labelledby="instead" className="flex flex-col gap-4">
          <h2 id="instead" className="heading">Compare with one of these instead</h2>
          <p className="text-sm text-muted-foreground">The {shortName(gone)} is no longer for sale. These are like it, and still are.</p>
          <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {alternatives.map((hit) => (
              <li key={hit.id} className="flex flex-col gap-2">
                <AdCard ad={toAdCard(hit)} className="h-full" comparable={false} />
                <Link href={compareHref(stays.slug, hit.slug)} className="text-sm font-medium text-primary hover:underline">
                  Compare with the {shortName(stays)}
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

function VehicleHead({ facts }: { facts: CompareFacts }) {
  return (
    <article className="flex min-w-0 flex-col gap-2">
      <Link href={`/ads/${facts.slug}`} className="relative block aspect-[4/3] overflow-hidden bg-subtle">
        {facts.coverImageUrl ? (
          <Image src={facts.coverImageUrl} alt={facts.title} fill unoptimized sizes="(min-width: 1024px) 40vw, 50vw" className="object-cover" />
        ) : (
          <span className="absolute inset-0 grid place-items-center text-muted-foreground"><CarFrontIcon className="size-10" /></span>
        )}
        {!facts.live && <StatusBadge tone="sold" className="absolute top-2 left-2">No longer for sale</StatusBadge>}
      </Link>
      <h2 className="line-clamp-2 text-sm font-semibold sm:text-base">
        <Link href={`/ads/${facts.slug}`} className="hover:text-primary">{facts.title}</Link>
      </h2>
      {facts.price != null && facts.currency && <p className="text-lg font-bold tabular-nums sm:text-xl">{formatPrice(facts.price, facts.currency)}</p>}
      <p className="flex items-center gap-1 text-xs text-muted-foreground">
        {facts.dealer ? <StoreIcon aria-hidden className="size-3.5" /> : <UserRoundIcon aria-hidden className="size-3.5" />}
        {facts.dealer ? "Dealer" : "Private seller"}{facts.city && ` · ${facts.city}`}
      </p>
    </article>
  );
}
