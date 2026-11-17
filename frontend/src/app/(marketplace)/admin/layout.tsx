import type { Metadata } from "next";
import { AdminNav } from "@/components/admin/admin-nav";
import { RequireAuth } from "@/components/auth/require-auth";
import { AREA_GRID } from "@/components/layout/side-nav";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Admin", robots: { index: false } };

// Signed-in area: the session lives in browser memory, so the server renders the guard's
// loading screen and each page only renders in the browser. The pages below therefore opt out
// of instant-navigation validation (`export const instant = false`): there is no
// server-rendered page content for it to check.
export default function AdminLayout({ children }: LayoutProps<"/admin">) {
  return (
    <Container className={AREA_GRID}>
      <aside className="flex min-w-0 flex-col gap-6">
        <div className="flex flex-col gap-2">
          <p className="eyebrow">Moderation</p>
          <h1 className="text-[2rem] leading-none font-bold tracking-[-0.04em]">Admin</h1>
        </div>
        <AdminNav />
      </aside>
      <div className="min-w-0">
        <RequireAuth role={["MODERATOR", "ADMIN"]}>{children}</RequireAuth>
      </div>
    </Container>
  );
}
