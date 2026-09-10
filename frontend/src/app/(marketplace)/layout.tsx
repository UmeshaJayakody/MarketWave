import { SiteFooter } from "@/components/layout/site-footer";
import { SiteHeader } from "@/components/layout/site-header";

/** Chrome for the marketplace itself; dealer sites render their own header and footer. */
export default function MarketplaceLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      <a href="#main"
        className="day fixed top-2 left-2 z-50 -translate-y-20 bg-background px-4 py-2.5 text-sm font-semibold shadow-overlay focus-visible:translate-y-0">
        Skip to content
      </a>
      <SiteHeader />
      <main id="main" tabIndex={-1} className="flex flex-1 flex-col outline-none">{children}</main>
      <SiteFooter />
    </>
  );
}
