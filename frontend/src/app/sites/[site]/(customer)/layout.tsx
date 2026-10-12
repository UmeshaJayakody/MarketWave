import type { Metadata } from "next";
import { headers } from "next/headers";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { SiteShell } from "@/blocks/site-renderer";
import { Skeleton } from "@/components/ui/skeleton";
import { featureOn } from "@/lib/sites/customer-paths";
import { getPublishedSite } from "@/lib/sites/server";
import { SITE_BASE_HEADER } from "@/lib/tenancy";

export async function generateMetadata(props: LayoutProps<"/sites/[site]">): Promise<Metadata> {
  const { site: handle } = await props.params;
  const site = await open(handle);
  return { title: { template: `%s | ${site.store.name}`, default: site.store.name }, robots: { index: false } };
}

/**
 * The site, if its customer pages are open here: on the dealer's own address (proxy.ts sets the
 * base header to "" there; it is missing when /sites/... is opened directly), published, with
 * accounts switched on. Otherwise the pages are not found.
 */
async function open(handle: string) {
  if ((await headers()).get(SITE_BASE_HEADER) !== "") notFound();
  const site = await getPublishedSite(handle);
  if (!site?.document || !featureOn(site.document, "accounts")) notFound();
  return { ...site, document: site.document };
}

/**
 * A dealer site's customer pages (sign-in, sign-up and the account), in the site's own frame.
 * Only on the dealer's own address (proxy.ts sends the path fallback there), and only while the
 * dealer has customer accounts switched on.
 */
export default function CustomerLayout({ children, params }: LayoutProps<"/sites/[site]">) {
  return (
    <Suspense fallback={<div className="flex flex-1 flex-col gap-4 p-10" aria-busy><Skeleton className="h-12 w-full" /><Skeleton className="h-96 w-full" /></div>}>
      <CustomerFrame params={params}>{children}</CustomerFrame>
    </Suspense>
  );
}

async function CustomerFrame({ params, children }: Pick<LayoutProps<"/sites/[site]">, "params" | "children">) {
  const { site: handle } = await params;
  const site = await open(handle);
  return <SiteShell document={site.document} store={site.store} base="" account>{children}</SiteShell>;
}
