import { AccountNav } from "@/components/account/account-nav";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

export default function AccountLayout({ children }: LayoutProps<"/account">) {
  return (
    <Container className="grid gap-8 py-10 md:grid-cols-[200px_1fr]">
      <aside className="flex flex-col gap-4">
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
