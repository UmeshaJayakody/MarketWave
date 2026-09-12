import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";
import { WantedForm } from "@/components/wanted/wanted-form";
import { BackLink } from "@/components/ui/back-link";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";

export const metadata: Metadata = { title: "Post a wanted request", robots: { index: false } };

// Signed-in only: rendered in the browser after the session check.
export const instant = false;

export default function NewWantedPage() {
  return (
    <>
      <PageHeader eyebrow="Wanted" title="Post a wanted request" width="max-w-3xl"
        back={<BackLink href="/wanted">All wanted requests</BackLink>}
        description="Say what you want. We'll tell you when a vehicle that fits is listed, and sellers can offer you theirs." />
      <Container className="max-w-3xl pt-8 pb-16 sm:pt-10">
        <RequireAuth>
          <WantedForm />
        </RequireAuth>
      </Container>
    </>
  );
}
