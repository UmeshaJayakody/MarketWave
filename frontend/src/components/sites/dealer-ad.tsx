import { ArrowLeftIcon, CalendarIcon, MapPinIcon } from "lucide-react";
import Link from "next/link";
import { ContactButtons } from "@/components/listings/contact-buttons";
import { PhotoGallery } from "@/components/listings/photo-gallery";
import { SpecList } from "@/components/listings/spec-list";
import { ViewBeacon } from "@/components/listings/view-beacon";
import { PreorderPanel } from "@/components/preorders/preorder-panel";
import { Badge } from "@/components/ui/badge";
import { Card } from "@/components/ui/card";
import { Price } from "@/components/ui/price";
import { RelativeTime } from "@/components/ui/relative-time";
import { label } from "@/lib/listings/format";
import type { AdDetail } from "@/lib/listings/types";
import type { PublicStore } from "@/lib/sites/types";

const MARKETPLACE_URL = process.env.NEXT_PUBLIC_MARKETPLACE_URL ?? "http://localhost:3000";

/**
 * One of the store's ads on its own website: the marketplace ad page's parts, in the
 * dealer's theme, with the store (not the individual seller) as the contact.
 */
export function DealerAd({ ad, store, base }: { ad: AdDetail; store: PublicStore; base: string }) {
  const sold = ad.status === "SOLD";
  const preOrder = ad.availability?.type === "PRE_ORDER";
  return (
    <article className="mx-auto flex max-w-6xl flex-col gap-6 px-4 py-8 @3xl:px-8">
      <ViewBeacon adId={ad.id} />
      <Link href={base || "/"} className="flex w-fit items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> All vehicles
      </Link>
      <div className="grid gap-8 @4xl:grid-cols-[minmax(0,1fr)_340px]">
        <div className="flex min-w-0 flex-col gap-6">
          <PhotoGallery photos={ad.photos} title={ad.title} />
          <div className="flex flex-col gap-2">
            <div className="flex flex-wrap gap-2">
              {preOrder && <Badge className="border-transparent bg-brand text-brand-foreground">Pre-order</Badge>}
              <Badge variant="secondary">{label(ad.vehicle.condition)}</Badge>
              {sold && <Badge variant="destructive">Sold</Badge>}
            </div>
            <h1 className="text-2xl font-bold tracking-tight @3xl:text-3xl">{ad.title}</h1>
            <p className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-muted-foreground">
              <span className="flex items-center gap-1"><MapPinIcon className="size-4" /> {ad.city}</span>
              {ad.publishedAt && <span className="flex items-center gap-1"><CalendarIcon className="size-4" /> <RelativeTime iso={ad.publishedAt} prefix="Listed " /></span>}
            </p>
          </div>
          <SpecList vehicle={ad.vehicle} availability={ad.availability} />
          {ad.description && <p className="leading-relaxed whitespace-pre-line">{ad.description}</p>}
        </div>
        <aside className="flex flex-col gap-4 @4xl:sticky @4xl:top-24 @4xl:self-start">
          <Card className="gap-3">
            <Price amount={ad.price} currency={ad.currency} size="xl" />
            <p className="text-sm text-muted-foreground">
              {preOrder && "Expected price. "}{ad.negotiable ? "Price is negotiable" : "Fixed price"}
            </p>
          </Card>
          {!sold && preOrder && (
            <PreorderPanel adId={ad.id} ownerId={ad.ownerId} adPath={`${base}/vehicles/${ad.slug}`} availability={ad.availability}
              site={{ marketplaceUrl: MARKETPLACE_URL, storeName: store.name }} />
          )}
          <Card className="gap-4">
            <p className="font-semibold">{store.name}</p>
            {[store.address, store.city].filter(Boolean).length > 0 && (
              <p className="text-sm text-muted-foreground">{[store.address, store.city].filter(Boolean).join(", ")}</p>
            )}
            <ContactButtons phone={sold ? null : (store.phone ?? ad.contactPhone)} country={store.country} />
          </Card>
          <a href={`${MARKETPLACE_URL}/ads/${ad.slug}`} className="text-center text-xs text-muted-foreground hover:text-foreground">
            Also on MarketWave
          </a>
        </aside>
      </div>
    </article>
  );
}
