import {
  BikeIcon,
  BusIcon,
  CarFrontIcon,
  CarIcon,
  GlobeIcon,
  MessagesSquareIcon,
  PaletteIcon,
  ShieldCheckIcon,
  SparklesIcon,
  TruckIcon,
} from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";
import { LatestAds, LatestAdsSkeleton } from "@/components/listings/latest-ads";
import { SearchBox } from "@/components/search/search-box";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { Container } from "@/components/ui/container";
import { getStats } from "@/lib/search/server";

const CATEGORIES = [
  { slug: "cars", label: "Cars", icon: CarIcon },
  { slug: "suvs", label: "SUVs & Jeeps", icon: CarFrontIcon },
  { slug: "vans", label: "Vans", icon: BusIcon },
  { slug: "motorcycles", label: "Motorcycles", icon: BikeIcon },
  { slug: "lorries", label: "Lorries & trucks", icon: TruckIcon },
  { slug: "three-wheelers", label: "Three-wheelers", icon: CarIcon },
];

const FEATURES = [
  {
    icon: SparklesIcon,
    title: "Search the way you talk",
    body: "“Family SUV under 8 million near Kandy” works. AI search understands what you mean, not just keywords.",
  },
  {
    icon: MessagesSquareIcon,
    title: "Chat with sellers instantly",
    body: "Real-time chat on every ad, preorders for incoming stock, and alerts when a match for your wanted request appears.",
  },
  {
    icon: ShieldCheckIcon,
    title: "Moderated listings",
    body: "Every ad passes automatic checks and a moderator review before it goes live.",
  },
];

export default function HomePage() {
  return (
    <>
      <section className="relative overflow-hidden border-b bg-gradient-to-b from-primary/10 via-background to-background">
        <Container className="flex flex-col items-center gap-8 py-16 text-center sm:py-24">
          <Badge variant="secondary" className="px-3 py-1">
            <GlobeIcon /> Sri Lanka &middot; more countries coming soon
          </Badge>
          <h1 className="max-w-3xl text-4xl font-bold tracking-tight text-balance sm:text-6xl">
            Find your next vehicle, <span className="text-primary">from people you can trust</span>
          </h1>
          <p className="max-w-2xl text-lg text-muted-foreground text-pretty">
            Thousands of cars, bikes and commercial vehicles from private sellers and dealers, searchable by price,
            location, or just a description of what you need.
          </p>

          <div className="w-full max-w-2xl">
            <SearchBox size="lg" />
          </div>

          <Suspense fallback={<CategoryTiles counts={null} />}>
            <CategoryTilesWithCounts />
          </Suspense>
        </Container>
      </section>

      <Suspense fallback={<LatestAdsSkeleton />}>
        <LatestAds />
      </Suspense>

      <Suspense fallback={null}>
        <PopularMakes />
      </Suspense>

      <section className="border-t">
        <Container className="grid gap-6 py-16 md:grid-cols-3">
          {FEATURES.map(({ icon: Icon, title, body }) => (
            <Card key={title}>
              <Icon className="size-6 text-primary" />
              <CardTitle>{title}</CardTitle>
              <CardDescription className="text-base">{body}</CardDescription>
            </Card>
          ))}
        </Container>
      </section>

      <section className="border-y bg-muted/40">
        <Container className="grid items-center gap-10 py-16 lg:grid-cols-2">
          <div className="flex flex-col gap-4">
            <Badge variant="accent">
              <PaletteIcon /> For dealers
            </Badge>
            <h2 className="text-3xl font-bold tracking-tight sm:text-4xl">Your showroom, your own website</h2>
            <p className="text-lg text-muted-foreground">
              Every dealer gets a branded site at <span className="font-mono text-foreground">yourname.marketwave.lk</span>.
              Pick a template, drag sections into place, set your colors and fonts, and publish. Your live stock
              appears automatically.
            </p>
            <div className="flex flex-wrap gap-3">
              <Button asChild size="lg">
                <Link href="/dealers/join">Open your dealer website</Link>
              </Button>
              <Button asChild size="lg" variant="outline">
                <Link href="/dealers">See dealer sites</Link>
              </Button>
            </div>
          </div>

          <div aria-hidden className="rounded-2xl border bg-card p-3 shadow-xl">
            <div className="flex items-center gap-1.5 border-b pb-3">
              <span className="size-3 rounded-full bg-destructive/60" />
              <span className="size-3 rounded-full bg-warning/70" />
              <span className="size-3 rounded-full bg-success/60" />
              <span className="ml-3 rounded-md bg-muted px-3 py-1 font-mono text-xs text-muted-foreground">
                toyotalanka.marketwave.lk
              </span>
            </div>
            <div className="grid gap-3 pt-3">
              <div className="h-28 rounded-lg bg-gradient-to-r from-primary to-primary/60" />
              <div className="grid grid-cols-3 gap-3">
                {[0, 1, 2].map((i) => (
                  <div key={i} className="flex flex-col gap-2 rounded-lg border p-2">
                    <div className="h-14 rounded bg-muted" />
                    <div className="h-2 w-3/4 rounded bg-muted" />
                    <div className="h-2 w-1/2 rounded bg-accent/60" />
                  </div>
                ))}
              </div>
            </div>
          </div>
        </Container>
      </section>
    </>
  );
}

async function CategoryTilesWithCounts() {
  const stats = await getStats();
  return <CategoryTiles counts={stats ? Object.fromEntries(stats.categories.map((c) => [c.value, c.count])) : null} />;
}

function CategoryTiles({ counts }: { counts: Record<string, number> | null }) {
  return (
    <ul className="grid w-full max-w-4xl grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
      {CATEGORIES.map(({ slug, label, icon: Icon }) => (
        <li key={slug}>
          <Link
            href={`/vehicles?category=${slug}`}
            className="flex flex-col items-center gap-1 rounded-xl border bg-card p-4 text-sm font-medium shadow-sm transition hover:-translate-y-0.5 hover:border-primary/40 hover:shadow-md"
          >
            <Icon className="size-6 text-primary" />
            {label}
            <span className="text-xs font-normal text-muted-foreground">
              {counts ? `${(counts[slug] ?? 0).toLocaleString("en")} ads` : " "}
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

async function PopularMakes() {
  const stats = await getStats();
  if (!stats || stats.brands.length === 0) return null;
  return (
    <section aria-labelledby="makes-heading" className="border-t">
      <Container className="flex flex-col gap-5 py-12">
        <h2 id="makes-heading" className="text-2xl font-bold tracking-tight">Popular makes</h2>
        <ul className="flex flex-wrap gap-2">
          {stats.brands.map((brand) => (
            <li key={brand.value}>
              <Link
                href={`/vehicles?brand=${brand.value}`}
                className="flex items-center gap-2 rounded-full border bg-card px-4 py-2 text-sm font-medium transition hover:border-primary/40 hover:text-primary"
              >
                {brand.label}
                <span className="text-xs text-muted-foreground">{brand.count.toLocaleString("en")}</span>
              </Link>
            </li>
          ))}
        </ul>
      </Container>
    </section>
  );
}
