import { CalendarIcon, ChevronRightIcon, EyeIcon, MapPinIcon, ShieldAlertIcon, StoreIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { AdCard } from "@/components/listings/ad-card";
import { LikeButton } from "@/components/listings/like-button";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { ReportDialog } from "@/components/listings/report-dialog";
import { AuctionPanel } from "@/components/auctions/auction-panel";
import { ReservePanel } from "@/components/preorders/reserve-panel";
import { SellerCard } from "@/components/listings/seller-card";
import { SpecList } from "@/components/listings/spec-list";
import { ViewBeacon } from "@/components/listings/view-beacon";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Card } from "@/components/ui/card";
import { Container } from "@/components/ui/container";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import { getAd, getSimilar, getTaxonomy } from "@/lib/listings/server";
import { getPriceInsight } from "@/lib/search/server";
import { PriceInsight } from "@/components/listings/price-insight";
import type { AdDetail } from "@/lib/listings/types";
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
 * Public ad page. The whole page renders from one cached, anonymous API read, so popular
 * ads are served from the cache; the first visit to any ad gets an instant shell while it
 * renders (ISR). The viewer's saved state and view counting happen in the browser.
 */
export default function AdPage(props: PageProps<"/ads/[slug]">) {
  return (
    <Container className="py-6 sm:py-10">
      <Suspense fallback={<AdSkeleton />}>
        <Ad params={props.params} />
      </Suspense>
    </Container>
  );
}

async function Ad({ params }: Pick<PageProps<"/ads/[slug]">, "params">) {
  const { slug } = await params;
  const ad = await getAd(slug);
  if (!ad) notFound();

  const { vehicle } = ad;
  const sold = ad.status === "SOLD";
  const [taxonomy, insight] = await Promise.all([getTaxonomy().catch(() => null), sold ? null : getPriceInsight(ad.id)]);
  const brandSlug = taxonomy?.brands.find((brand) => brand.id === vehicle.brandId)?.slug;
  const brandHref = brandSlug ? `/vehicles?brand=${brandSlug}` : "/vehicles";

  return (
    <article className="flex flex-col gap-8">
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: jsonLd(ad) }} />
      <ViewBeacon adId={ad.id} />

      <nav aria-label="Breadcrumb" className="flex flex-wrap items-center gap-1 text-sm text-muted-foreground">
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

      {/* Phones: gallery and title, then price and contact, then the details. Desktop: the
          price and contact column sits on the right and stays in view while scrolling. */}
      <div className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_360px]">
        <div className="flex min-w-0 flex-col gap-8">
          <PhotoGallery photos={ad.photos} title={ad.title} />

          <section className="flex flex-col gap-3" aria-labelledby="ad-title">
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="secondary">{label(vehicle.condition)}</Badge>
              {sold && <Badge variant="destructive">Sold</Badge>}
              {ad.negotiable && <Badge variant="outline">Negotiable</Badge>}
            </div>
            <h1 id="ad-title" className="text-2xl font-bold tracking-tight text-balance sm:text-3xl">{ad.title}</h1>
            <p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted-foreground">
              <span className="flex items-center gap-1"><MapPinIcon className="size-4" /> {ad.city}</span>
              {ad.publishedAt && <span className="flex items-center gap-1"><CalendarIcon className="size-4" /> <RelativeTime iso={ad.publishedAt} prefix="Posted " /></span>}
              <span className="flex items-center gap-1"><EyeIcon className="size-4" /> {ad.viewCount.toLocaleString("en")} {ad.viewCount === 1 ? "view" : "views"}</span>
            </p>
          </section>
        </div>

        <aside className="flex flex-col gap-4 lg:sticky lg:top-24 lg:col-start-2 lg:row-span-2 lg:row-start-1 lg:self-start">
          <AuctionPanel adId={ad.id} adPath={`/ads/${ad.slug}`} />
          <Card className="gap-3">
            <p className="text-3xl font-bold text-primary">{formatPrice(ad.price, ad.currency)}</p>
            <p className="text-sm text-muted-foreground">{ad.negotiable ? "Price is negotiable" : "Fixed price"}</p>
            {insight && <PriceInsight insight={insight} />}
            <LikeButton adId={ad.id} initialLiked={ad.likedByMe} initialCount={ad.likeCount} />
          </Card>
          {ad.store && (
            <Card className="flex-row items-center gap-3">
              <StoreIcon className="size-5 shrink-0 text-primary" />
              <div className="min-w-0">
                <p className="text-sm text-muted-foreground">Sold by dealer</p>
                <a href={siteUrl(ad.store.handle, ROOT_DOMAIN, PROTOCOL)} className="font-semibold hover:text-primary hover:underline">
                  {ad.store.name}
                </a>
              </div>
            </Card>
          )}
          {!sold && <ReservePanel adId={ad.id} ownerId={ad.ownerId} adPath={`/ads/${ad.slug}`} currency={ad.currency} />}
          <SellerCard seller={ad.seller} phone={sold ? null : ad.contactPhone} country={ad.country}
            chat={sold ? null : { adId: ad.id, ownerId: ad.ownerId, adPath: `/ads/${ad.slug}` }} />
          <Card className="gap-2 bg-muted/40 text-sm">
            <p className="flex items-center gap-2 font-semibold"><ShieldAlertIcon className="size-4 text-warning" /> Stay safe</p>
            <ul className="list-disc space-y-1 pl-5 text-muted-foreground">
              <li>Inspect the vehicle and its documents in person.</li>
              <li>Never pay a deposit before seeing the vehicle.</li>
              <li>Check the chassis number matches the registration.</li>
            </ul>
          </Card>
          <ReportDialog adId={ad.id} />
        </aside>

        <div className="flex min-w-0 flex-col gap-8 lg:col-start-1">
          <section className="flex flex-col gap-4" aria-labelledby="specs-heading">
            <h2 id="specs-heading" className="text-xl font-semibold">Specifications</h2>
            <SpecList vehicle={vehicle} />
          </section>

          {ad.description && (
            <section className="flex flex-col gap-3" aria-labelledby="description-heading">
              <h2 id="description-heading" className="text-xl font-semibold">Description</h2>
              <p className="leading-relaxed whitespace-pre-line text-pretty">{ad.description}</p>
            </section>
          )}
        </div>
      </div>

      <Suspense fallback={null}>
        <Similar ad={ad} />
      </Suspense>
    </article>
  );
}

async function Similar({ ad }: { ad: AdDetail }) {
  const similar = await getSimilar(ad);
  if (similar.length === 0) return null;
  return (
    <section className="flex flex-col gap-4 border-t pt-8" aria-labelledby="similar-heading">
      <h2 id="similar-heading" className="text-xl font-semibold">Similar vehicles</h2>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {similar.map((card) => <AdCard key={card.id} ad={card} />)}
      </div>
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
    <div className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_360px]" aria-busy>
      <div className="flex flex-col gap-4">
        <Skeleton className="aspect-[4/3] w-full rounded-xl" />
        <Skeleton className="h-8 w-3/4" />
        <Skeleton className="h-4 w-1/2" />
      </div>
      <div className="flex flex-col gap-4">
        <Skeleton className="h-32 w-full rounded-xl" />
        <Skeleton className="h-48 w-full rounded-xl" />
      </div>
    </div>
  );
}
