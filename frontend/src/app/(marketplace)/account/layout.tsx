import { AccountNav } from "@/components/account/account-nav";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { RequireAuth } from "@/components/auth/require-auth";
import { AREA_GRID } from "@/components/layout/side-nav";
import { Container } from "@/components/ui/container";

// Signed-in area: the session lives in browser memory, so the server renders the guard's
// loading screen and each page only renders in the browser. The pages below therefore opt out
// of instant-navigation validation (`export const instant = false`): there is no
// server-rendered page content for it to check.
export default function AccountLayout({ children }: LayoutProps<"/account">) {
  return (
    <Container className={AREA_GRID}>
      <aside className="flex min-w-0 flex-col gap-6">
        <div className="flex flex-col gap-2">
          <p className="eyebrow">Your MarketWave</p>
          <h1 className="text-[2rem] leading-none font-bold tracking-[-0.04em]">My account</h1>
        </div>
        <AccountNav />
      </aside>
      <RequireAuth>
        <div className="flex min-w-0 flex-col gap-6">
          <VerifyEmailBanner />
          {children}
        </div>
      </RequireAuth>
    </Container>
  );
}
