import { AccountNav } from "@/components/account/account-nav";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

// Signed-in area: the session lives in browser memory, so the server renders the guard's
// skeleton and each page only renders in the browser. The pages below therefore opt out
// of instant-navigation validation (`export const instant = false`): there is no
// server-rendered page content for it to check.
export default function AccountLayout({ children }: LayoutProps<"/account">) {
  return (
    <Container className="grid gap-8 py-10 md:grid-cols-[200px_1fr]">
      <aside className="flex min-w-0 flex-col gap-4">
        <h1 className="text-2xl font-bold tracking-tight">My account</h1>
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
