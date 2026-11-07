import { Suspense } from "react";
import { CompareTray } from "@/components/compare/compare-tray";
import { SiteFooter } from "@/components/layout/site-footer";
import { SiteHeader } from "@/components/layout/site-header";
import { SkipLink } from "@/components/layout/skip-link";

/** Chrome for the marketplace itself; dealer sites render their own header and footer. */
export default function MarketplaceLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      <SkipLink />
      <SiteHeader />
      <main id="main" tabIndex={-1} className="flex flex-1 flex-col outline-none">{children}</main>
      <SiteFooter />
      {/* It reads the path: outside Suspense that would hold back every dynamic route's prerender. */}
      <Suspense fallback={null}>
        <CompareTray />
      </Suspense>
    </>
  );
}
