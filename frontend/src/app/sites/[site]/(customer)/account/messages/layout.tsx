import type { Metadata } from "next";
import { Suspense } from "react";
import { MessagesShell } from "@/components/chat/messages-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Messages" };

/** The customer's conversations with the dealer: the inbox and the open one, framed in the account. */
export default function SiteMessagesLayout({ children }: LayoutProps<"/sites/[site]/account/messages">) {
  return (
    <Suspense fallback={<LogoLoader neutral className="h-[32rem]" />}>
      <MessagesShell framed>{children}</MessagesShell>
    </Suspense>
  );
}
