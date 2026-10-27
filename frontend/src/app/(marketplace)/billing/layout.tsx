import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Payment", robots: { index: false } };

/** Checkout and the page the payment gateway sends people back to. */
export default function BillingLayout({ children }: LayoutProps<"/billing">) {
  return (
    <Container className="py-16">
      <RequireAuth>{children}</RequireAuth>
    </Container>
  );
}
