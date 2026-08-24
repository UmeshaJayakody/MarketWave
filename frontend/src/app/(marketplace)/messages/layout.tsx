import type { Metadata } from "next";
import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { MessagesShell } from "@/components/chat/messages-shell";
import { Container } from "@/components/ui/container";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Messages", robots: { index: false } };

export default function MessagesLayout({ children }: LayoutProps<"/messages">) {
  return (
    <Container className="py-6 sm:py-8">
      <RequireAuth>
        <Suspense fallback={<Skeleton className="h-[calc(100dvh-7rem)]" />}>
          <MessagesShell>{children}</MessagesShell>
        </Suspense>
      </RequireAuth>
    </Container>
  );
}
