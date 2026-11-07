import { ArrowRightIcon, CalendarIcon, ChevronRightIcon, EyeIcon, LineChartIcon, MapPinIcon, ShieldAlertIcon, StoreIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { AuctionPanel } from "@/components/auctions/auction-panel";
import { AdCard } from "@/components/listings/ad-card";
import { CompareButton } from "@/components/compare/compare-button";
import { LikeButton } from "@/components/listings/like-button";
import { MobileContactBar } from "@/components/listings/mobile-contact-bar";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { PriceHistorySection } from "@/components/listings/price-history";
import { PriceInsight } from "@/components/listings/price-insight";
import { ReportDialog } from "@/components/listings/report-dialog";
import { SellerCard } from "@/components/listings/seller-card";
import { SpecList } from "@/components/listings/spec-list";
import { ViewBeacon } from "@/components/listings/view-beacon";
import { PreorderPanel } from "@/components/preorders/preorder-panel";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { Price } from "@/components/ui/price";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import { getAd, getSimilar, getStoreAds, getTaxonomy } from "@/lib/listings/server";
import type { AdDetail } from "@/lib/listings/types";
import { getPriceHistory, getPriceInsight } from "@/lib/search/server";
import { siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

export async function generateMetadata({ params }: PageProps<"/ads/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const ad = await getAd(slug);
  if (!ad) return { title: "Ad not found", robots: { index: false } };

  const price = formatPrice(ad.price, ad.currency);
  const description = [
    `${ad.vehicle.manufactureYear} ${ad.vehicle.brand} ${ad.vehicle.model} for ${price} in ${ad.city}.`,
    formatMileage(ad.vehicle.mileageKm),
    label(ad.vehicle.fuelType),
    label(ad.vehicle.transmission),
  ]
    .filter(Boolean)
    .join(" ");
  const image = ad.photos[0]?.largeUrl;

  return {
    title: `${ad.title} - ${price}`,
    description,
    alternates: { canonical: `/ads/${ad.slug}` },
    openGraph: { type: "website", title: ad.title, description, images: image ? [{ url: image }] : undefined },
    twitter: { card: image ? "summary_large_image" : "summary" },
  };
}

/**
 * Public ad page. The whole page renders from cached, anonymous API reads, so popular ads are
 * served from the cache; the first visit to any ad gets an instant shell while it renders
 * (ISR). The viewer's saved state and view counting happen in the browser. Below the ad:
 * how its spec's price has moved, the dealer's other stock, and similar vehicles.
 */
export default function AdPage(props: PageProps<"/ads/[slug]">) {
  return (
    <Suspense fallback={<AdSkeleton />}>
      <Ad params={props.params} />
    </Suspense>
  );
}

async function Ad({ params }: Pick<PageProps<"/ads/[slug]">, "params">) {
  const { slug } = await params;
  const ad = await getAd(slug);
  if (!ad) notFound();

  const { vehicle } = ad;
  const sold = ad.status === "SOLD";
  const preOrder = ad.availability?.type === "PRE_ORDER";
  const [taxonomy, insight, history] = await Promise.all([
    getTaxonomy().catch(() => null),
    sold ? null : getPriceInsight(ad.id),
    getPriceHistory(ad.id),
  ]);
  const brandSlug = taxonomy?.brands.find((brand) => brand.id === vehicle.brandId)?.slug;
  const brandHref = brandSlug ? `/vehicles?brand=${brandSlug}` : "/vehicles";

  return (
    // Room at the bottom on phones for the fixed contact bar.
    <article className="flex flex-col max-lg:pb-20">
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: jsonLd(ad) }} />
      <ViewBeacon adId={ad.id} />

      <Container className="flex flex-col gap-6 pt-6 pb-14 sm:pt-8 sm:pb-20">
        <nav aria-label="Breadcrumb" className="flex flex-wrap items-center gap-1.5 text-[0.8125rem] text-muted-foreground">
          <Link href="/vehicles" className="hover:text-foreground">Vehicles</Link>
          <ChevronRightIcon className="size-3.5" />
          <Link href={brandHref} className="hover:text-foreground">{vehicle.brand}</Link>
          <ChevronRightIcon className="size-3.5" />
          <span className="text-foreground">{vehicle.model}</span>
        </nav>

        {sold && (
          <Alert variant="info" className="text-base">
            This vehicle has been sold. Browse <Link href={brandHref} className="font-medium underline">similar {vehicle.brand} vehicles</Link>.
          </Alert>
        )}

        {/* Phones: gallery and title, then price and contact, then the details, with a contact
            bar fixed at the bottom. Desktop: the price and contact column sits on the right and,
            on screens tall enough to show all of it, stays in view while scrolling. */}
        <div className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_380px] lg:gap-10">
          <div className="flex min-w-0 flex-col gap-7">
            <PhotoGallery photos={ad.photos} title={ad.title} />

            <section className="flex flex-col gap-3" aria-labelledby="ad-title">
              <div className="flex flex-wrap items-center gap-1.5">
                {preOrder && <Badge className="border-transparent bg-brand text-brand-foreground">Pre-order</Badge>}
                <Badge variant="secondary">{label(vehicle.condition)}</Badge>
                {sold && <Badge variant="destructive">Sold</Badge>}
                {ad.negotiable && <Badge variant="outline">Negotiable</Badge>}
                {insight?.verdict === "BELOW" && <Badge variant="success">Good price</Badge>}
              </div>
              <h1 id="ad-title" className="text-[clamp(1.75rem,1.3rem+2vw,3rem)] leading-none font-bold tracking-[-0.04em] text-balance">
                {ad.title}
              </h1>
              <p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted-foreground">
                <span className="flex items-center gap-1"><MapPinIcon className="size-4" /> {ad.city}</span>
                {ad.publishedAt && <span className="flex items-center gap-1"><CalendarIcon className="size-4" /> <RelativeTime iso={ad.publishedAt} prefix="Posted " /></span>}
                <span className="flex items-center gap-1"><EyeIcon className="size-4" /> {ad.viewCount.toLocaleString("en")} {ad.viewCount === 1 ? "view" : "views"}</span>
              </p>
            </section>
          </div>

          <aside className="flex flex-col gap-3 lg:col-start-2 lg:row-span-2 lg:row-start-1 lg:self-start lg:[@media(min-height:860px)]:sticky lg:[@media(min-height:860px)]:top-[calc(var(--header-h)+1.5rem)]">
            <AuctionPanel adId={ad.id} adPath={`/ads/${ad.slug}`} />
            <Card className="gap-3.5">
              <Price amount={ad.price} currency={ad.currency} size="xl" />
              <p className="text-sm text-muted-foreground">
                {preOrder && "Expected price. "}{ad.negotiable ? "Price is negotiable" : "Fixed price"}
              </p>
              {insight && <PriceInsight insight={insight} />}
              <div className="flex flex-wrap gap-2">
                {history && history.months.length > 0 && (
                  <Button asChild variant="outline" size="sm"><a href="#price-history"><LineChartIcon /> Price history</a></Button>
                )}
                <LikeButton adId={ad.id} initialLiked={ad.likedByMe} initialCount={ad.likeCount} />
                {!sold && (
                  <CompareButton variant="page"
                    item={{ id: ad.id, slug: ad.slug, title: ad.title, imageUrl: ad.photos[0]?.thumbUrl ?? null, price: ad.price, currency: ad.currency }} />
                )}
              </div>
            </Card>
            {ad.store && (
              <Card className="flex-row items-center gap-3">
                <span className="flex size-10 shrink-0 items-center justify-center rounded-md bg-foreground text-background"><StoreIcon className="size-5" /></span>
                <div className="min-w-0">
                  <p className="caps text-muted-foreground">Sold by dealer</p>
                  <a href={siteUrl(ad.store.handle, ROOT_DOMAIN, PROTOCOL)} className="font-semibold hover:text-primary hover:underline">
                    {ad.store.name}
                  </a>
                </div>
              </Card>
            )}
            {!sold && preOrder && (
              <PreorderPanel adId={ad.id} ownerId={ad.ownerId} adPath={`/ads/${ad.slug}`} availability={ad.availability} />
            )}
            <SellerCard seller={ad.seller} phone={sold ? null : ad.contactPhone} country={ad.country}
              chat={sold ? null : { adId: ad.id, ownerId: ad.ownerId, adPath: `/ads/${ad.slug}` }} />
          </aside>

          <div className="flex min-w-0 flex-col gap-10 lg:col-start-1">
            <section className="flex flex-col gap-4" aria-labelledby="specs-heading">
              <h2 id="specs-heading" className="heading">Specifications</h2>
              <SpecList vehicle={vehicle} availability={ad.availability} />
            </section>

            {ad.description && (
              <section className="flex flex-col gap-3" aria-labelledby="description-heading">
                <h2 id="description-heading" className="heading">About this vehicle</h2>
                <p className="max-w-3xl leading-relaxed whitespace-pre-line text-pretty text-muted-foreground">{ad.description}</p>
              </section>
            )}

            <section aria-labelledby="safety-heading" className="flex flex-col gap-3 rounded-xl border bg-subtle p-5 sm:flex-row sm:items-start sm:justify-between sm:gap-8">
              <div className="flex flex-col gap-2 text-sm">
                <h2 id="safety-heading" className="eyebrow flex items-center gap-2"><ShieldAlertIcon className="size-4" /> Stay safe</h2>
                <ul className="list-disc space-y-1 pl-5 text-muted-foreground marker:text-primary">
                  {preOrder ? (
                    <>
                      <li>Pay any deposit to the dealer&apos;s business account, and ask for a receipt.</li>
                      <li>Get the price, the arrival date and the refund terms in writing first.</li>
                      <li>Inspect the vehicle and its documents before paying the rest.</li>
                    </>
                  ) : (
                    <>
                      <li>Inspect the vehicle and its documents in person.</li>
                      <li>Never pay a deposit before seeing the vehicle.</li>
                      <li>Check the chassis number matches the registration.</li>
                    </>
                  )}
                </ul>
              </div>
              <ReportDialog adId={ad.id} />
            </section>
          </div>
        </div>
      </Container>

      <MobileContactBar price={ad.price} currency={ad.currency} phone={sold ? null : ad.contactPhone}
        chat={sold ? null : { adId: ad.id, ownerId: ad.ownerId, adPath: `/ads/${ad.slug}` }} />

      <Suspense fallback={null}>
        <PriceHistorySection adId={ad.id} />
      </Suspense>

      {ad.store && (
        <Suspense fallback={null}>
          <DealerStock ad={ad} />
        </Suspense>
      )}

      <Suspense fallback={null}>
        <Similar ad={ad} />
      </Suspense>
    </article>
  );
}

/** The dealer's other live ads, with a way to their own website. */
async function DealerStock({ ad }: { ad: AdDetail }) {
  const store = ad.store!;
  const ads = await getStoreAds(store.id, ad.id);
  if (ads.length === 0) return null;
  const site = siteUrl(store.handle, ROOT_DOMAIN, PROTOCOL);
  return (
    <section aria-labelledby="dealer-heading" className="pb-14 sm:pb-20">
      <Container>
        <SectionHeading compact id="dealer-heading" eyebrow="Same dealer" title={`More from ${store.name}`}
          aside={<a href={site} className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">
            Visit {site.replace(/^https?:\/\//, "")} <ArrowRightIcon className="size-4" />
          </a>} />
        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {ads.map((card) => <li key={card.id}><AdCard ad={card} className="h-full" /></li>)}
        </ul>
      </Container>
    </section>
  );
}

async function Similar({ ad }: { ad: AdDetail }) {
  const similar = await getSimilar(ad);
  if (similar.length === 0) return null;
  return (
    <section aria-labelledby="similar-heading" className="pb-14 sm:pb-20">
      <Container>
        <SectionHeading compact id="similar-heading" eyebrow="Similar vehicles" title={`More ${ad.vehicle.brand} vehicles like this`}
          aside={<Link href={`/vehicles?q=${encodeURIComponent(`${ad.vehicle.brand} ${ad.vehicle.model}`)}`}
            className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">
            See all <ArrowRightIcon className="size-4" />
          </Link>} />
        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {similar.map((card) => <li key={card.id}><AdCard ad={card} className="h-full" /></li>)}
        </ul>
      </Container>
    </section>
  );
}

/** schema.org Car + Offer, so search engines can show price and availability. */
function jsonLd(ad: AdDetail): string {
  const data = {
    "@context": "https://schema.org",
    "@type": "Car",
    name: ad.title,
    description: ad.description ?? undefined,
    image: ad.photos.map((photo) => photo.largeUrl).filter(Boolean),
    brand: { "@type": "Brand", name: ad.vehicle.brand },
    model: ad.vehicle.model,
    vehicleModelDate: String(ad.vehicle.manufactureYear),
    mileageFromOdometer: ad.vehicle.mileageKm == null ? undefined : { "@type": "QuantitativeValue", value: ad.vehicle.mileageKm, unitCode: "KMT" },
    fuelType: label(ad.vehicle.fuelType) ?? undefined,
    vehicleTransmission: label(ad.vehicle.transmission) ?? undefined,
    itemCondition: ad.vehicle.condition === "USED" ? "https://schema.org/UsedCondition" : "https://schema.org/NewCondition",
    offers: {
      "@type": "Offer",
      price: ad.price,
      priceCurrency: ad.currency,
      availability: ad.status === "SOLD" ? "https://schema.org/SoldOut" : "https://schema.org/InStock",
      areaServed: ad.city,
    },
  };
  // "<" escaped so text in the ad can never close the script tag.
  return JSON.stringify(data).replace(/</g, "\\u003c");
}

function AdSkeleton() {
  return (
    <Container className="grid gap-8 py-8 lg:grid-cols-[minmax(0,1fr)_380px]" aria-busy>
      <div className="flex flex-col gap-4">
        <Skeleton className="aspect-[16/10] w-full" />
        <Skeleton className="h-10 w-3/4" />
        <Skeleton className="h-4 w-1/2" />
      </div>
      <div className="flex flex-col gap-3">
        <Skeleton className="h-36 w-full" />
        <Skeleton className="h-48 w-full" />
      </div>
    </Container>
  );
}
