import type { Metadata } from "next";
import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { SellerGate } from "@/components/seller/seller-gate";
import { SellerNav, SellerNavLinks } from "@/components/seller/seller-nav";
import { AREA_GRID } from "@/components/layout/side-nav";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Seller dashboard", robots: { index: false } };

// Signed-in area: the session lives in browser memory, so the server renders the guard's
// loading screen and each page only renders in the browser. The pages below therefore opt out
// of instant-navigation validation (`export const instant = false`): there is no
// server-rendered page content for it to check.
export default function SellerLayout({ children }: LayoutProps<"/seller">) {
  return (
    <Container className={AREA_GRID}>
      <aside className="flex min-w-0 flex-col gap-6">
        <div className="flex flex-col gap-2">
          <p className="eyebrow">Seller dashboard</p>
          <h1 className="text-[2rem] leading-none font-bold tracking-[-0.04em]">Selling</h1>
        </div>
        <Suspense fallback={<SellerNavLinks pathname="" />}>
          <SellerNav />
        </Suspense>
      </aside>
      <div className="min-w-0">
        <RequireAuth>
          <SellerGate>{children}</SellerGate>
        </RequireAuth>
      </div>
    </Container>
  );
}
