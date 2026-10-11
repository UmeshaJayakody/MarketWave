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
  const site = await getPublishedSite(handle);
  const name = site?.store.name ?? "";
  return { title: { template: `%s | ${name}`, default: name }, robots: { index: false } };
}

/**
 * A dealer site's customer pages (sign-in, sign-up and the account), in the site's own frame.
 * Only on the dealer's own address: proxy.ts sends the path fallback there, and these pages
 * aren't served when the dealer has switched customer accounts off.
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
  // Set by proxy.ts on a dealer's address; missing when /sites/... is opened directly.
  if ((await headers()).get(SITE_BASE_HEADER) !== "") notFound();
  const site = await getPublishedSite(handle);
  if (!site?.document || !featureOn(site.document, "accounts")) notFound();
  return <SiteShell document={site.document} store={site.store} base="" account>{children}</SiteShell>;
}
