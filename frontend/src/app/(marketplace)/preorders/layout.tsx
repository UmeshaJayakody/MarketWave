import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Reservation", robots: { index: false } };

/** A reservation is shared by its buyer and seller, so it lives outside both dashboards. */
export default function PreordersLayout({ children }: LayoutProps<"/preorders">) {
  return (
    <Container className="pt-8 pb-16 sm:pt-12">
      <RequireAuth>{children}</RequireAuth>
    </Container>
  );
}
