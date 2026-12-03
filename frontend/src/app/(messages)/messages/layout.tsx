import type { Metadata } from "next";
import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { MessagesShell } from "@/components/chat/messages-shell";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Messages", robots: { index: false } };

/** Edge to edge on phones; a framed two-pane window from md up, still the height of the screen. */
export default function MessagesLayout({ children }: LayoutProps<"/messages">) {
  return (
    <Container className="flex min-h-0 flex-1 flex-col max-md:px-0 md:py-6">
      <RequireAuth>
        <Suspense fallback={<LogoLoader className="h-[calc(100dvh-var(--header-h))] md:h-[calc(100dvh-var(--header-h)-3rem)]" />}>
          <MessagesShell>{children}</MessagesShell>
        </Suspense>
      </RequireAuth>
    </Container>
  );
}
