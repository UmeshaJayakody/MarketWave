import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";
import { WantedForm } from "@/components/wanted/wanted-form";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Post a wanted request", robots: { index: false } };

// Signed-in only: rendered in the browser after the session check.
export const instant = false;

export default function NewWantedPage() {
  return (
    <Container className="max-w-2xl py-10">
      <div className="mb-6">
        <h1 className="text-3xl font-bold tracking-tight">Post a wanted request</h1>
        <p className="text-muted-foreground">Say what you want. We&apos;ll tell you when a vehicle that fits is listed, and sellers can offer you theirs.</p>
      </div>
      <RequireAuth>
        <WantedForm />
      </RequireAuth>
    </Container>
  );
}
