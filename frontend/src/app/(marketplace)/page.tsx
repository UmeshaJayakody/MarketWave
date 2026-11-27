import { ArrowRightIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { HomeAuctions } from "@/components/auctions/home-auctions";
import { AssistantLauncher } from "@/components/assistant/assistant-launcher";
import { DealerSitePreview } from "@/components/home/dealer-site-preview";
import { FeatureBand } from "@/components/home/feature-band";
import { GuidesTeaser } from "@/components/home/guides-teaser";
import { HeroSlider } from "@/components/home/hero-slider";
import { HERO_SLIDES } from "@/components/home/hero-slides";
import { StationStrip } from "@/components/home/station-strip";
import { TripBand } from "@/components/home/trip-band";
import { TypeTiles, VEHICLE_TYPES } from "@/components/home/type-tiles";
import { LogoLoader } from "@/components/layout/logo-loader";
import { LatestAds } from "@/components/listings/latest-ads";
import { ComingSoon } from "@/components/preorders/coming-soon";
import { SearchBox } from "@/components/search/search-box";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { getStats } from "@/lib/search/server";
import { getDealerDirectory } from "@/lib/sites/server";

const EXAMPLES = [
  { href: "/vehicles?category=motorcycles&priceMax=1500000", label: "Bikes under 1.5M" },
  { href: "/vehicles?category=pickups&fuel=diesel", label: "Diesel cabs" },
  { href: "/vehicles?category=suvs&transmission=automatic", label: "Automatic SUVs" },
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

const DEALER_POINTS = [
  "Pick a template, then arrange sections by dragging them",
  "Your colours, fonts and logo across the whole site",
  "New ads appear on your site the moment they go live",
  "Publish, keep versions, and roll back in one click",
];

export default function HomePage() {
  return (
    <>
      {/* Exactly one window tall, under the see-through header; the next section starts below the fold. */}
      <section data-hero-overlay aria-labelledby="hero-title"
        className="photo-band dark:glow-brand relative isolate -mt-[var(--header-h)] h-svh min-h-[560px] overflow-hidden [--glow-x:4%] [--glow-y:100%]">
        <HeroSlider slides={HERO_SLIDES}>
          <div className="mx-auto flex w-full max-w-7xl flex-1 flex-col px-4 pt-[calc(42svh-1.25rem)] sm:px-6 md:pt-[calc(48svh-1.5rem)] lg:justify-center lg:px-8 lg:pt-[var(--header-h)]">
            {/* From lg up the column stops short of the photo's vehicle (see .hero-photo). */}
            <div className="w-full max-w-xl lg:max-w-[calc(35%-0.5rem)]">
              <p className="eyebrow">Sri Lanka&apos;s vehicle marketplace</p>
              <h1 id="hero-title" className="display mt-3 lg:mt-5">Search.<br />Compare.<br />Drive.</h1>
              <p className="mt-4 hidden max-w-md text-[1.0625rem] text-muted-foreground sm:block dark:text-night-subtle lg:mt-6 [@media(min-height:700px)]:block">
                Cars, bikes and commercial vehicles from sellers and dealers across the island.
              </p>
              <div className="day mt-5 lg:mt-8">
                <SearchBox size="lg" />
              </div>
              <div className="mt-3 hidden flex-wrap items-center gap-2 text-[0.8125rem] text-muted-foreground [@media(min-height:820px)]:flex dark:text-night-muted">
                <span>Popular:</span>
                {EXAMPLES.map((example) => (
                  <Link key={example.href} href={example.href}
                    className="border border-border-strong px-2.5 py-1 text-muted-foreground transition-colors hover:border-primary hover:text-foreground dark:border-white/15 dark:text-night-subtle dark:hover:border-brand dark:hover:text-night-foreground">
                    {example.label}
                  </Link>
                ))}
              </div>
              <div className="mt-6 hidden flex-wrap gap-3 sm:flex lg:mt-7">
                <Button asChild size="lg"><Link href="/vehicles">Browse vehicles</Link></Button>
                <Button asChild size="lg" variant="outline"><Link href="/sell">Sell your vehicle</Link></Button>
              </div>
            </div>
          </div>
        </HeroSlider>
      </section>

      <section aria-labelledby="types-title" className="py-16 sm:py-24">
        <Container>
          <SectionHeading id="types-title" eyebrow="Browse by type" title={<>Every kind of vehicle,<br />in one place.</>}
            aside={<Suspense fallback={<HomeStats total={null} dealers={null} />}><HomeStatsLoaded /></Suspense>} />
          <Suspense fallback={<TypeTiles counts={null} />}>
            <TypeTilesWithCounts />
          </Suspense>
        </Container>
      </section>

      <Suspense fallback={<LogoLoader size="section" className="min-h-96" />}>
        <LatestAds />
      </Suspense>

      <Suspense fallback={null}>
        <ComingSoon />
      </Suspense>

      <FeatureBand />

      <HomeAuctions />

      <section aria-labelledby="how-title" className="py-16 sm:py-24">
        <Container>
          <SectionHeading id="how-title" eyebrow="How MarketWave works" title={<>From search to keys<br />in four steps.</>}
            aside="Every step happens on MarketWave, where an ad can be reported if something feels wrong." />
          <ol className="grid gap-px border bg-border sm:grid-cols-2 lg:grid-cols-4">
            {STEPS.map((step, index) => (
              <li key={step.title} className="flex flex-col gap-3 bg-background p-6 lg:p-7">
                <span className="font-mono text-xs text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                <h3 className="text-lg font-semibold tracking-tight">{step.title}</h3>
                <p className="text-sm text-muted-foreground">{step.body}</p>
              </li>
            ))}
          </ol>
        </Container>
      </section>

      <Suspense fallback={null}>
        <PopularMakes />
      </Suspense>

      <StationStrip />

      <TripBand />

      <section aria-labelledby="dealers-title" className="border-y bg-subtle py-16 sm:py-24">
        <Container className="grid items-center gap-12 lg:grid-cols-2 lg:gap-16">
          <div>
            <p className="eyebrow">For dealers</p>
            <h2 id="dealers-title" className="title mt-3.5">Your showroom,<br />your own website.</h2>
            <p className="mt-5 max-w-lg text-muted-foreground">
              Every dealer gets a branded site at <span className="border-b border-primary font-semibold text-foreground">yourname.marketwave.lk</span>,
              built in a drag-and-drop editor and stocked from your live ads.
            </p>
            <ul className="my-7 flex flex-col gap-3">
              {DEALER_POINTS.map((point) => (
                <li key={point} className="flex items-baseline gap-3">
                  <span aria-hidden className="size-2 shrink-0 -translate-y-px bg-brand" />
                  {point}
                </li>
              ))}
            </ul>
            <div className="flex flex-wrap gap-3">
              <Button asChild size="lg"><Link href="/dealers/join">Open your dealer website</Link></Button>
              <Button asChild size="lg" variant="outline"><Link href="/dealers">See dealer sites</Link></Button>
            </div>
          </div>
          <DealerSitePreview />
        </Container>
      </section>

      <Suspense fallback={null}>
        <GuidesTeaser />
      </Suspense>

      <section aria-labelledby="faq-title" className="border-t py-16 sm:py-24">
        <Container className="grid gap-8 lg:grid-cols-[1fr_1.4fr] lg:gap-16">
          <div>
            <p className="eyebrow">Questions</p>
            <h2 id="faq-title" className="title mt-3.5">Asked often</h2>
          </div>
          <div>
            {FAQ.map((item, index) => (
              <details key={item.q} open={index === 0} className="group border-t last:border-b">
                <summary className="flex list-none items-center justify-between gap-4 py-5 font-semibold [&::-webkit-details-marker]:hidden">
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

      <section aria-labelledby="cta-title" className="night hairline-brand relative isolate overflow-hidden">
        <Image src="/images/auth/sign-up.jpg" alt="" fill sizes="100vw" className="-z-20 object-cover" />
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,rgb(6_6_7/0.94)_0%,rgb(6_6_7/0.6)_55%,rgb(6_6_7/0.25)_100%)]" />
        <Container className="flex flex-col items-start gap-5 py-20 sm:py-32">
          <p className="eyebrow">Ready when you are</p>
          <h2 id="cta-title" className="display max-w-3xl">Your next vehicle is one search away.</h2>
          <p className="text-night-subtle">Every ad is checked before it goes live.</p>
          <div className="mt-2 flex flex-wrap gap-3">
            <Button asChild size="lg"><Link href="/vehicles">Start searching</Link></Button>
            <Button asChild size="lg" variant="outline"><Link href="/sell">Sell your vehicle</Link></Button>
          </div>
        </Container>
      </section>

      {/* Last, so the keyboard reaches it after the page. */}
      <AssistantLauncher />
    </>
  );
}

async function HomeStatsLoaded() {
  const [stats, dealers] = await Promise.all([getStats(), getDealerDirectory()]);
  return <HomeStats total={stats?.total ?? null} dealers={dealers.length || null} />;
}

function HomeStats({ total, dealers }: { total: number | null; dealers: number | null }) {
  const items = [
    { value: total == null ? "–" : total.toLocaleString("en"), label: "Live ads" },
    { value: dealers == null ? "–" : dealers.toLocaleString("en"), label: "Dealer websites" },
    { value: String(VEHICLE_TYPES.length), label: "Vehicle types" },
  ];
  return (
    <dl className="grid grid-cols-3 border-t">
      {items.map((item, index) => (
        <div key={item.label} className={`flex flex-col-reverse gap-0.5 pt-3 ${index > 0 ? "border-l pl-4" : "pr-4"}`}>
          <dt className="text-xs text-muted-foreground">{item.label}</dt>
          <dd className="font-mono text-[clamp(1.25rem,1.1rem+0.8vw,1.75rem)] font-semibold tracking-tight text-foreground tabular-nums">{item.value}</dd>
        </div>
      ))}
    </dl>
  );
}

async function TypeTilesWithCounts() {
  const stats = await getStats();
  return <TypeTiles counts={stats ? Object.fromEntries(stats.categories.map((c) => [c.value, c.count])) : null} />;
}

async function PopularMakes() {
  const stats = await getStats();
  if (!stats || stats.brands.length === 0) return null;
  return (
    <section aria-labelledby="makes-heading" className="border-t py-16 sm:py-24">
      <Container>
        <SectionHeading id="makes-heading" eyebrow="Popular makes" title="What people are selling"
          aside={<Link href="/vehicles" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">All vehicles <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid grid-cols-2 border-t border-l sm:grid-cols-3 lg:grid-cols-6">
          {stats.brands.map((brand) => (
            <li key={brand.value} className="border-r border-b">
              <Link href={`/vehicles?brand=${brand.value}`}
                className="flex h-full flex-col gap-1 px-4 py-4 transition-colors hover:bg-subtle">
                <span className="font-semibold">{brand.label}</span>
                <span className="font-mono text-xs text-muted-foreground tabular-nums">{brand.count.toLocaleString("en")} ads</span>
              </Link>
            </li>
          ))}
        </ul>
      </Container>
    </section>
  );
}
