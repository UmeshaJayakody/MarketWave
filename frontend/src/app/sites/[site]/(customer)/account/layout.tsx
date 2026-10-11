import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { RequireAuth } from "@/components/auth/require-auth";
import { SiteAccountHeader, SiteAccountNav } from "@/components/sites/site-account-area";

// The customer's account on a dealer's site, like MarketWave's: the session lives in browser
// memory, so the pages below render in the browser after the guard (`instant = false`).
export default function SiteAccountLayout({ children }: LayoutProps<"/sites/[site]/account">) {
  return (
    <div className="mx-auto grid max-w-6xl gap-8 px-4 pt-8 pb-16 @3xl:grid-cols-[220px_minmax(0,1fr)] @3xl:gap-12 @3xl:px-8 @3xl:pt-12">
      <aside className="flex min-w-0 flex-col gap-6">
        <SiteAccountHeader />
        <SiteAccountNav />
      </aside>
      <RequireAuth>
        <div className="flex min-w-0 flex-col gap-6">
          <VerifyEmailBanner />
          {children}
        </div>
      </RequireAuth>
    </div>
  );
}
