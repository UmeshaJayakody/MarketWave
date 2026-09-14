import { BadgeCheckIcon, FlagIcon, ScanSearchIcon, UserCheckIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { TypeTiles } from "@/components/home/type-tiles";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { CtaPanel } from "@/components/ui/empty-state";
import { PageHeader, SectionHeading } from "@/components/ui/headings";
import { StatTile } from "@/components/ui/stat-tile";
import { getStats } from "@/lib/search/server";
import { getDealerDirectory } from "@/lib/sites/server";

export const metadata: Metadata = {
  title: "About MarketWave",
  description: "Sri Lanka's vehicle marketplace: checked ads, honest price guidance, and a website for every dealer.",
};

const CHECKS = [
  { icon: ScanSearchIcon, title: "Automatic checks on every ad", body: "Before an ad goes live we look for prices far below the market, phone numbers hidden in the text, duplicate ads, wording we do not allow and signs of scams." },
  { icon: UserCheckIcon, title: "A person checks new sellers", body: "A new seller's first ad, and anything the checks flag, is reviewed by our team before buyers see it." },
  { icon: BadgeCheckIcon, title: "Confirmed accounts", body: "Sellers, bidders and buyers who reserve confirm their email first, and messages stay on MarketWave, where they can be reported." },
  { icon: FlagIcon, title: "Every report is read", body: "Anyone can report an ad. Our team reviews each report and removes ads that break the rules." },
];

const FEATURES = [
  { title: "Search that reads sentences", body: "Type “diesel van under 25 million near Kandy” and get the filters, with the closest matches first." },
  { title: "Price history on every ad", body: "See what a model has been asking month by month, and how this ad compares, before you make an offer." },
  { title: "Chat, bid or reserve", body: "Talk to sellers in real time, bid in timed auctions, or reserve a vehicle that is still on its way." },
  { title: "A website for every dealer", body: "Dealers get their own branded site, built in a drag-and-drop editor and stocked from their live ads." },
  { title: "Wanted requests", body: "Post what you are looking for. New ads that fit are matched to you, and sellers can offer theirs." },
  { title: "My Garage", body: "Add the vehicle you own and see what similar ones are listed for today." },
];

export default function AboutPage() {
  return (
    <>
      <PageHeader eyebrow="About MarketWave" title="Buying a vehicle should feel safe."
        description="MarketWave is Sri Lanka's vehicle marketplace for private sellers and dealers: every ad checked, prices you can compare, and a website for every dealer." />

      <Container className="flex flex-col gap-16 pt-10 pb-16 sm:gap-24 sm:pt-14 sm:pb-24">
        <section aria-labelledby="why-title" className="grid gap-10 lg:grid-cols-[1.2fr_1fr] lg:gap-16">
          <div className="flex flex-col gap-4">
            <p className="eyebrow">Why we built it</p>
            <h2 id="why-title" className="title">A vehicle is the biggest thing most people buy, after a home.</h2>
            <p className="text-muted-foreground">
              Yet buying one online too often means guessing whether an ad is real and whether the price is fair. MarketWave
              puts checks in front of every ad and real numbers behind every price, so buyers can decide with confidence and
              honest sellers stand out.
            </p>
            <p className="text-muted-foreground">
              Dealers get more than a listing: their own website on a marketwave.lk address, always showing their current
              stock, with their colours, their pages and their name on it.
            </p>
          </div>
          <Suspense fallback={<Stats total={null} dealers={null} />}>
            <StatsLoaded />
          </Suspense>
        </section>

        <section aria-labelledby="checks-title">
          <SectionHeading id="checks-title" eyebrow="Trust" title="How every ad is checked"
            aside="Checks catch most problems before anyone sees them. The rest is what reports are for." />
          <ol className="grid gap-px border bg-border md:grid-cols-2">
            {CHECKS.map(({ icon: Icon, title, body }, index) => (
              <li key={title} className="flex gap-4 bg-background p-6">
                <span className="font-mono text-xs text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                <div className="flex flex-col gap-2">
                  <h3 className="flex items-center gap-2 text-lg font-semibold tracking-tight"><Icon aria-hidden className="size-4 text-muted-foreground" /> {title}</h3>
                  <p className="text-sm text-muted-foreground">{body}</p>
                </div>
              </li>
            ))}
          </ol>
        </section>

        <section aria-labelledby="features-title">
          <SectionHeading id="features-title" eyebrow="What you can do" title="Everything in one place" />
          <ul className="grid gap-x-10 gap-y-8 sm:grid-cols-2 lg:grid-cols-3">
            {FEATURES.map((feature) => (
              <li key={feature.title} className="flex flex-col gap-2 border-t pt-5">
                <h3 className="font-semibold">{feature.title}</h3>
                <p className="text-sm text-muted-foreground">{feature.body}</p>
              </li>
            ))}
          </ul>
        </section>

        <section aria-labelledby="types-title">
          <SectionHeading id="types-title" eyebrow="Browse by type" title="Every kind of vehicle" compact />
          <TypeTiles counts={null} />
        </section>

        <CtaPanel eyebrow="Get started" title="Find your next vehicle, or sell yours."
          action={<>
            <Button asChild><Link href="/vehicles">Browse vehicles</Link></Button>
            <Button asChild variant="outline"><Link href="/sell">Post an ad</Link></Button>
          </>}>
          Free ads every month for every seller.
        </CtaPanel>
      </Container>
    </>
  );
}

async function StatsLoaded() {
  const [stats, dealers] = await Promise.all([getStats(), getDealerDirectory()]);
  return <Stats total={stats?.total ?? null} dealers={dealers.length || null} />;
}

function Stats({ total, dealers }: { total: number | null; dealers: number | null }) {
  return (
    <div className="grid grid-cols-2 gap-3 self-start">
      <StatTile label="Live ads" value={total == null ? "–" : total.toLocaleString("en")} href="/vehicles" hint="Browse them" />
      <StatTile label="Dealer websites" value={dealers == null ? "–" : dealers.toLocaleString("en")} href="/dealers" hint="Find a dealer" />
      <StatTile label="Vehicle types" value="8" hint="Cars to buses" />
      <StatTile label="Free ads" value="Every month" hint="For every seller" className="[&>span:nth-child(2)]:text-xl" />
    </div>
  );
}
