import type { Metadata } from "next";
import { AdminNav } from "@/components/admin/admin-nav";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Admin", robots: { index: false } };

// Signed-in area: the session lives in browser memory, so the server renders the guard's
// skeleton and each page only renders in the browser. The pages below therefore opt out
// of instant-navigation validation (`export const instant = false`): there is no
// server-rendered page content for it to check.
export default function AdminLayout({ children }: LayoutProps<"/admin">) {
  return (
    <Container className="grid gap-8 py-10 md:grid-cols-[200px_1fr]">
      <aside className="flex min-w-0 flex-col gap-4">
        <h1 className="text-2xl font-bold tracking-tight">Admin</h1>
        <AdminNav />
      </aside>
      <div className="min-w-0">
        <RequireAuth role={["MODERATOR", "ADMIN"]}>{children}</RequireAuth>
      </div>
    </Container>
  );
}
