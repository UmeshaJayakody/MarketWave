import { ArrowRightIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { HomeAuctions } from "@/components/auctions/home-auctions";
import { LatestAds, LatestAdsSkeleton } from "@/components/listings/latest-ads";
import { SearchBox } from "@/components/search/search-box";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { getStats } from "@/lib/search/server";
import { getDealerDirectory } from "@/lib/sites/server";

const CATEGORIES = [
  { slug: "cars", label: "Cars", short: "Cars" },
  { slug: "suvs", label: "SUVs & Jeeps", short: "SUVs" },
  { slug: "vans", label: "Vans", short: "Vans" },
  { slug: "pickups", label: "Cabs & pickups", short: "Cabs" },
  { slug: "motorcycles", label: "Motorcycles", short: "Bikes" },
  { slug: "three-wheelers", label: "Three-wheelers", short: "Three-wheelers" },
  { slug: "lorries", label: "Lorries & trucks", short: "Lorries" },
  { slug: "buses", label: "Buses", short: "Buses" },
];

const EXAMPLES = [
  { href: "/vehicles?fuel=hybrid&priceMax=6000000", label: "Hybrid under 6 million" },
  { href: "/vehicles?category=pickups&fuel=diesel", label: "Diesel cabs" },
  { href: "/vehicles?brand=toyota&model=aqua", label: "Toyota Aqua" },
];

const STEPS = [
  {
    title: "Search the way you talk",
    body: "Type “hybrid hatchback under 7 million near Kandy”. You get the filters, and the closest matches first.",
  },
  {
    title: "Know the fair price",
    body: "Every ad shows how its price compares with similar vehicles, and how that model's price has moved month by month.",
  },
  {
    title: "Chat, reserve or bid",
    body: "Message the seller live, reserve incoming stock, or bid in a timed auction that a late bid can extend.",
  },
  {
    title: "Meet and buy safely",
    body: "Every ad passes automatic checks and a moderator before it goes live. Inspect the vehicle and its papers in person.",
  },
];

const TOOLS = [
  {
    big: "Price check",
    title: "On every ad",
    body: "“Good price: 12% below similar ads”, with the range similar vehicles are listed for, and the model's price history.",
    href: "/vehicles",
  },
  {
    big: "My Garage",
    title: "What is yours worth?",
    body: "Add the vehicle you own and see what it would sell for today, from similar ads listed now.",
    href: "/account/garage",
  },
  {
    big: "Wanted",
    title: "Tell sellers what you need",
    body: "Post what you are looking for. New ads that fit are matched to you, and sellers can offer theirs.",
    href: "/wanted",
  },
];

const FAQ = [
  {
    q: "Is it free to post an ad?",
    a: "Every seller gets free ads each month in each category. After that, an ad needs a paid slot; packs of 5 or 10 cost less per ad.",
  },
  {
    q: "How does search understand a sentence?",
    a: "Rules read prices, years, places and vehicle types from what you type. When an AI model is available it adds what the rules missed, and only what your sentence actually says.",
  },
  {
    q: "What is the price history on an ad?",
    a: "The average asking price each month of vehicles with the same make, model and year, fuel and gearbox, from the first one listed on MarketWave to today.",
  },
  {
    q: "How do dealer websites work?",
    a: "Open a store, pick a template and arrange sections in the editor. Your site lives at its own address and shows your live ads automatically.",
  },
  {
    q: "When does an auction end?",
    a: "At the time shown, unless someone bids in the last two minutes: then it runs two minutes past that bid, so everyone can answer.",
  },
];

export default function HomePage() {
  return (
    <>
      <section aria-labelledby="hero-title" className="night relative isolate overflow-hidden">
        <Image src="/images/hero.jpg" alt="" fill priority sizes="100vw" className="-z-20 object-cover object-[72%_50%]" />
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,rgb(10_10_11/0.95)_0%,rgb(10_10_11/0.8)_40%,rgb(10_10_11/0.2)_78%,rgb(10_10_11/0.4)_100%),linear-gradient(0deg,rgb(10_10_11/0.9)_0%,transparent_40%)]" />
        {/* Phones: the text spans the photo's bright side, so darken it all. */}
        <div aria-hidden className="absolute inset-0 -z-10 bg-[rgb(10_10_11/0.6)] md:hidden" />
        <Container className="grid gap-10 pt-14 pb-10 sm:pt-24">
          <div className="flex max-w-2xl flex-col">
            <p className="eyebrow">Sri Lanka&apos;s vehicle marketplace</p>
            <h1 id="hero-title" className="display mt-5">
              Search.<br />Compare.<br />Drive.
            </h1>
            <p className="mt-6 max-w-xl text-[1.0625rem] text-[#b9b7b0]">
              Cars, bikes and commercial vehicles from private sellers and dealers across the island. Describe what you
              need and MarketWave turns it into filters.
            </p>
            <div className="mt-8 w-full max-w-2xl">
              <SearchBox size="lg" />
            </div>
            <div className="mt-3.5 flex flex-wrap items-center gap-2 text-[0.8125rem] text-muted-foreground">
              <span>Popular:</span>
              {EXAMPLES.map((example) => (
                <Link key={example.href} href={example.href}
                  className="border px-2.5 py-1 text-[#c9c7c0] transition-colors hover:border-brand hover:text-foreground">
                  {example.label}
                </Link>
              ))}
            </div>
            <div className="mt-7 flex flex-wrap gap-3">
              <Button asChild size="lg"><Link href="/vehicles">Browse vehicles</Link></Button>
              <Button asChild size="lg" variant="outline"><Link href="/sell">Post an ad</Link></Button>
            </div>
          </div>
          <Suspense fallback={<HeroStats total={null} dealers={null} />}>
            <HeroStatsLoaded />
          </Suspense>
        </Container>
      </section>

      <section aria-labelledby="types-title" className="py-16 sm:py-24">
        <Container>
          <SectionHeading id="types-title" eyebrow="Browse by type" title={<>Every kind of vehicle,<br />in one place.</>}
            aside="From three-wheelers to tippers, listed by private sellers and dealers. Counts update as ads go live." />
          <Suspense fallback={<CategoryTiles counts={null} />}>
            <CategoryTilesWithCounts />
          </Suspense>
        </Container>
      </section>

      <Suspense fallback={<LatestAdsSkeleton />}>
        <LatestAds />
      </Suspense>

      <section aria-labelledby="how-title" className="night py-16 sm:py-24">
        <Container>
          <SectionHeading id="how-title" eyebrow="How MarketWave works" title={<>From search to keys<br />in four steps.</>}
            aside="Every step happens on MarketWave, where an ad can be reported if something feels wrong." />
          <div className="grid items-center gap-10 lg:grid-cols-[1.15fr_1fr] lg:gap-16">
            <ol>
              {STEPS.map((step, index) => (
                <li key={step.title} className="grid grid-cols-[56px_1fr] gap-x-0 gap-y-2 border-t py-5 last:border-b">
                  <span className="row-span-2 text-xl font-bold text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <h3 className="text-lg font-semibold tracking-tight">{step.title}</h3>
                  <p className="max-w-lg text-sm text-muted-foreground">{step.body}</p>
                </li>
              ))}
            </ol>
            <div className="relative aspect-[4/5] overflow-hidden">
              <Image src="/images/keys.jpg" alt="A car key being handed to a buyer" fill sizes="(min-width: 1024px) 40vw, 100vw"
                className="object-cover grayscale" />
            </div>
          </div>
        </Container>
      </section>

      <HomeAuctions />

      <Suspense fallback={null}>
        <PopularMakes />
      </Suspense>

      <section aria-labelledby="dealers-title" className="border-t py-16 sm:py-24">
        <Container className="grid items-center gap-10 lg:grid-cols-2 lg:gap-16">
          <div className="relative aspect-[5/4] overflow-hidden bg-night">
            <Image src="/images/showroom.jpg" alt="Cars on display in a showroom" fill sizes="(min-width: 1024px) 50vw, 100vw" className="object-cover" />
          </div>
          <div>
            <p className="eyebrow">For dealers</p>
            <h2 id="dealers-title" className="title mt-3.5">Your showroom,<br />your own website.</h2>
            <p className="mt-5 max-w-lg text-muted-foreground">
              Every dealer gets a branded site at <span className="border-b border-primary font-semibold text-foreground">yourname.marketwave.lk</span>,
              built in a drag-and-drop editor and stocked from your live ads.
            </p>
            <ul className="my-7 flex flex-col gap-3">
              {["Pick a template, then arrange sections by dragging them", "Your colours, fonts and logo across the whole site",
                "New ads appear on your site the moment they go live", "Publish, keep versions, and roll back in one click"].map((point) => (
                <li key={point} className="flex items-baseline gap-3">
                  <span aria-hidden className="size-2.5 shrink-0 translate-y-px bg-brand" />
                  {point}
                </li>
              ))}
            </ul>
            <div className="flex flex-wrap gap-3">
              <Button asChild size="lg"><Link href="/dealers/join">Open your dealer website</Link></Button>
              <Button asChild size="lg" variant="outline"><Link href="/dealers">See dealer sites</Link></Button>
            </div>
          </div>
        </Container>
      </section>

      <section aria-labelledby="tools-title" className="night py-16 sm:py-24">
        <Container>
          <SectionHeading id="tools-title" eyebrow="Buy and sell with numbers" title={<>Know the price<br />before you deal.</>}
            aside="Prices come from comparable vehicles on MarketWave, adjusted for year and mileage." />
          <div className="grid gap-px border bg-border md:grid-cols-3">
            {TOOLS.map((tool) => (
              <Link key={tool.big} href={tool.href} className="group flex flex-col gap-3 bg-background p-7 transition-colors hover:bg-card">
                <span className="text-[clamp(2rem,1.5rem+2vw,3rem)] leading-none font-bold tracking-[-0.04em]">
                  <em className="text-primary not-italic">{tool.big.split(" ")[0]}</em> {tool.big.split(" ").slice(1).join(" ")}
                </span>
                <span className="text-[1.0625rem] font-semibold">{tool.title}</span>
                <span className="text-sm text-muted-foreground">{tool.body}</span>
                <ArrowRightIcon className="mt-auto size-5 text-muted-foreground transition-transform group-hover:translate-x-1 group-hover:text-primary" />
              </Link>
            ))}
          </div>
        </Container>
      </section>

      <section aria-labelledby="faq-title" className="py-16 sm:py-24">
        <Container className="grid gap-8 lg:grid-cols-[1fr_1.4fr] lg:gap-16">
          <div>
            <p className="eyebrow">Questions</p>
            <h2 id="faq-title" className="title mt-3.5">Asked often</h2>
          </div>
          <div>
            {FAQ.map((item, index) => (
              <details key={item.q} open={index === 0} className="group border-t last:border-b">
                <summary className="flex cursor-pointer list-none items-center justify-between gap-4 py-5 font-semibold [&::-webkit-details-marker]:hidden">
                  {item.q}
                  <span aria-hidden className="text-xl leading-none font-medium text-primary group-open:hidden">+</span>
                  <span aria-hidden className="hidden text-xl leading-none font-medium text-primary group-open:inline">&minus;</span>
                </summary>
                <p className="max-w-2xl pb-5 text-[0.9375rem] text-muted-foreground">{item.a}</p>
              </details>
            ))}
          </div>
        </Container>
      </section>

      <section aria-labelledby="cta-title" className="night relative isolate overflow-hidden">
        <Image src="/images/night-drive.jpg" alt="" fill sizes="100vw" className="-z-20 object-cover" />
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,rgb(8_8_9/0.92)_0%,rgb(8_8_9/0.55)_55%,rgb(8_8_9/0.2)_100%)]" />
        <Container className="flex flex-col items-start gap-5 py-20 sm:py-40">
          <p className="eyebrow">Ready when you are</p>
          <h2 id="cta-title" className="text-[clamp(2.75rem,1.4rem+6vw,6rem)] leading-[0.92] font-bold tracking-[-0.05em]">Your next car<br />is one search away.</h2>
          <p className="text-[#b9b7b0]">Thousands of vehicles, checked before they go live.</p>
          <div className="mt-2 flex flex-wrap gap-3">
            <Button asChild size="lg"><Link href="/vehicles">Start searching</Link></Button>
            <Button asChild size="lg" variant="outline"><Link href="/sell">Sell your vehicle</Link></Button>
          </div>
        </Container>
      </section>
    </>
  );
}

async function HeroStatsLoaded() {
  const [stats, dealers] = await Promise.all([getStats(), getDealerDirectory()]);
  return <HeroStats total={stats?.total ?? null} dealers={dealers.length || null} />;
}

function HeroStats({ total, dealers }: { total: number | null; dealers: number | null }) {
  const items = [
    { value: total == null ? "–" : total.toLocaleString("en"), label: "Live ads" },
    { value: dealers == null ? "–" : dealers.toLocaleString("en"), label: "Dealer websites" },
    { value: String(CATEGORIES.length), label: "Vehicle types" },
  ];
  return (
    <dl className="grid w-full grid-cols-3 border-t md:max-w-[560px] md:justify-self-end">
      {items.map((item, index) => (
        <div key={item.label} className={`flex flex-col-reverse ${index > 0 ? "border-l py-4 pl-4" : "py-4 pr-4"}`}>
          <dt className="text-xs text-muted-foreground">{item.label}</dt>
          <dd className="text-[clamp(1.5rem,1.2rem+1.4vw,2.25rem)] font-bold tracking-[-0.03em] tabular-nums">{item.value}</dd>
        </div>
      ))}
    </dl>
  );
}

async function CategoryTilesWithCounts() {
  const stats = await getStats();
  return <CategoryTiles counts={stats ? Object.fromEntries(stats.categories.map((c) => [c.value, c.count])) : null} />;
}

function CategoryTiles({ counts }: { counts: Record<string, number> | null }) {
  return (
    <ul className="grid grid-cols-2 gap-1.5 lg:grid-cols-4">
      {CATEGORIES.map(({ slug, label, short }, index) => (
        <li key={slug}>
          <Link href={`/vehicles?category=${slug}`} className="group relative block aspect-[4/3.4] overflow-hidden bg-night text-white">
            <Image src={`/images/categories/${slug}.jpg`} alt="" fill sizes="(min-width: 1024px) 25vw, 50vw"
              className="object-cover brightness-[0.72] saturate-[0.55] transition duration-500 group-hover:scale-[1.04] group-hover:brightness-[0.85] group-hover:saturate-100" />
            <span aria-hidden className="absolute inset-0 bg-[linear-gradient(0deg,rgb(8_8_9/0.88)_0%,transparent_55%)]" />
            <span className="absolute inset-x-4 bottom-3.5 flex flex-col gap-0.5">
              <span className="caps text-brand">{String(index + 1).padStart(2, "0")} / {short}</span>
              <span className="text-[clamp(1rem,0.9rem+0.5vw,1.25rem)] font-bold tracking-tight">{label}</span>
              <span className="text-xs text-[#b8b6b0] tabular-nums">
                {counts ? `${(counts[slug] ?? 0).toLocaleString("en")} ads` : " "}
              </span>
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
    <section aria-labelledby="makes-heading" className="py-16 sm:py-24">
      <Container>
        <SectionHeading id="makes-heading" eyebrow="Popular makes" title="What people are selling"
          aside={<Link href="/vehicles" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">All vehicles <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid grid-cols-2 border-t border-l sm:grid-cols-3 lg:grid-cols-6">
          {stats.brands.map((brand) => (
            <li key={brand.value} className="border-r border-b">
              <Link href={`/vehicles?brand=${brand.value}`}
                className="flex h-full flex-col gap-1 bg-card px-4 py-4 transition-colors hover:bg-background">
                <span className="font-semibold">{brand.label}</span>
                <span className="text-xs text-muted-foreground tabular-nums">{brand.count.toLocaleString("en")} ads</span>
              </Link>
            </li>
          ))}
        </ul>
      </Container>
    </section>
  );
}
