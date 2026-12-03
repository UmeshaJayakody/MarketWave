import { ArrowRightIcon, GlobeIcon, LayersIcon, TicketIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { CtaPanel } from "@/components/ui/empty-state";
import { PageHeader, SectionHeading } from "@/components/ui/headings";
import { getPriceList } from "@/lib/billing/server";
import type { PackPrice, Terms } from "@/lib/billing/types";
import { formatPrice } from "@/lib/listings/format";
import { getTaxonomy } from "@/lib/listings/server";

export const metadata: Metadata = {
  title: "Pricing",
  description: "Free ads every month in every category. Pay only for extra ads, one at a time or in packs that cost less per ad.",
};

const STEPS = [
  { icon: TicketIcon, title: "Free ads first", body: "Each month you get free ads in every category. They reset on the 1st." },
  { icon: LayersIcon, title: "Then a slot per ad", body: "Need more? An ad slot is paid once and keeps the ad live for its full run." },
  { icon: GlobeIcon, title: "Packs cost less", body: "Buy 5 or 10 slots for a category and each ad costs less. Unused slots stay yours." },
];

const FAQ = [
  {
    q: "When do free ads reset?",
    a: "On the 1st of every month. An ad that is already live stays live; the count is for new ads posted that month.",
  },
  {
    q: "What happens when I run out of free ads?",
    a: "Your ad is saved and waits for a slot. Buy one, or a pack, and it goes on to review straight away.",
  },
  {
    q: "Do paid slots expire?",
    a: "No. Slots you buy stay on your account for that category until you use them.",
  },
  {
    q: "What does a dealer website cost?",
    a: "Opening a store and its website is free to start. Your ads count against the same free ads and slots as anyone's.",
  },
  {
    q: "How do I pay?",
    a: "Online through PayHere, Sri Lanka's payment gateway. You only pay when you buy slots; MarketWave never charges you automatically.",
  },
];

const packLabel = (pack: PackPrice) => `${pack.quantity} slots`;

export default function PricingPage() {
  return (
    <>
      <PageHeader eyebrow="Pricing" title="Free ads every month. Pay only for more."
        description="Every seller, private or dealer, gets free ads in each category every month. Extra ads need a slot, and packs make each one cheaper." />

      <Container className="flex flex-col gap-16 pt-10 pb-16 sm:gap-24 sm:pt-14 sm:pb-24">
        <ol className="grid gap-px border bg-border md:grid-cols-3">
          {STEPS.map(({ icon: Icon, title, body }, index) => (
            <li key={title} className="flex flex-col gap-3 bg-background p-6">
              <span className="flex items-center justify-between">
                <span className="font-mono text-xs text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                <Icon aria-hidden className="size-5 text-muted-foreground" />
              </span>
              <h2 className="text-lg font-semibold tracking-tight">{title}</h2>
              <p className="text-sm text-muted-foreground">{body}</p>
            </li>
          ))}
        </ol>

        <section aria-labelledby="prices-title">
          <SectionHeading id="prices-title" eyebrow="This month in Sri Lanka" title="Prices by vehicle type" compact
            aside="Prices are in Sri Lankan rupees, for ads posted this month." />
          <Suspense fallback={<LogoLoader className="h-96" />}>
            <PriceTable />
          </Suspense>
        </section>

        <section aria-labelledby="faq-title" className="grid gap-8 lg:grid-cols-[1fr_1.4fr] lg:gap-16">
          <div>
            <p className="eyebrow">Questions</p>
            <h2 id="faq-title" className="title mt-3.5">About paying</h2>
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
        </section>

        <CtaPanel eyebrow="Ready to sell?" title="Your first ads are free."
          action={<>
            <Button asChild><Link href="/sell">Post an ad</Link></Button>
            <Button asChild variant="outline"><Link href="/dealers/join">Open a dealer website</Link></Button>
          </>}>
          Most sellers never pay at all.
        </CtaPanel>
      </Container>
    </>
  );
}

async function PriceTable() {
  const [prices, taxonomy] = await Promise.all([getPriceList("LK"), getTaxonomy().catch(() => null)]);
  if (!prices) {
    return (
      <Alert variant="error">
        Prices couldn&apos;t load just now. Please try again in a minute, or see them when you post an ad.
      </Alert>
    );
  }
  // Every vehicle type, with its own terms where it has them and the country's defaults otherwise.
  const own = new Map(prices.categories.map((terms) => [terms.categoryId, terms]));
  const rows: (Terms & { name: string })[] = taxonomy
    ? taxonomy.categories.map((category) => ({ ...(own.get(category.id) ?? prices.defaults), categoryId: category.id, name: category.name }))
    : [...prices.categories.map((terms) => ({ ...terms, name: `Category ${terms.categoryId}` })), { ...prices.defaults, name: "Other vehicles" }];
  const packs = [...new Set(rows.flatMap((row) => row.packs.filter((pack) => pack.quantity > 1).map((pack) => pack.quantity)))].sort((a, b) => a - b);

  return (
    <div className="overflow-x-auto rounded-xl border">
      <table className="w-full min-w-[640px] border-collapse text-[0.9375rem] tabular-nums">
        <caption className="sr-only">Free ads and ad slot prices by vehicle type, this month</caption>
        <thead className="bg-subtle">
          <tr className="caps text-left text-muted-foreground">
            <th scope="col" className="px-4 py-3.5 font-bold">Vehicle type</th>
            <th scope="col" className="px-4 py-3.5 font-bold">Free each month</th>
            <th scope="col" className="px-4 py-3.5 font-bold">One extra ad</th>
            {packs.map((quantity) => <th key={quantity} scope="col" className="px-4 py-3.5 font-bold">Pack of {quantity}</th>)}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.categoryId ?? "all"} className="border-t">
              <th scope="row" className="px-4 py-4 text-left font-semibold">{row.name}</th>
              <td className="px-4 py-4">{row.freeAdsPerMonth} ads</td>
              <td className="px-4 py-4 font-semibold">{formatPrice(row.slotPrice, row.currency)}</td>
              {packs.map((quantity) => {
                const pack = row.packs.find((candidate) => candidate.quantity === quantity);
                return (
                  <td key={quantity} className="px-4 py-4">
                    {pack ? (
                      <span className="flex flex-col">
                        <span className="font-semibold" aria-label={`${packLabel(pack)} for ${formatPrice(pack.price, row.currency)}`}>
                          {formatPrice(pack.price, row.currency)}
                        </span>
                        {pack.discountPercent > 0 && <span className="text-xs text-success">Save {pack.discountPercent}%</span>}
                      </span>
                    ) : "–"}
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
      <p className="flex items-center gap-1.5 border-t bg-subtle px-4 py-3 text-xs text-muted-foreground">
        Buy slots any time from <Link href="/seller/billing" className="inline-flex items-center gap-1 font-semibold text-primary hover:underline">Billing <ArrowRightIcon className="size-3" /></Link>
      </p>
    </div>
  );
}
