import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Pre-order", robots: { index: false } };

/** A pre-order is shared by its buyer and the dealer, so it lives outside both dashboards. */
export default function PreordersLayout({ children }: LayoutProps<"/preorders">) {
  return (
    <Container className="pt-8 pb-16 sm:pt-12">
      <RequireAuth>{children}</RequireAuth>
    </Container>
  );
}
