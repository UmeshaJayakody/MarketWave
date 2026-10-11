"use client";

import { useParams } from "next/navigation";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";
import { ConversationList } from "./conversation-list";

/**
 * Inbox and open conversation side by side; on phones, one at a time (the list at
 * /messages, the conversation at /messages/{id}). Exactly as tall as the window under the
 * header (dvh, so the phone keyboard shrinks it rather than hiding the composer).
 */
export function MessagesShell({ children, framed = false }: {
  children: ReactNode;
  /** Inside a page (a dealer site's account) rather than filling the window. */
  framed?: boolean;
}) {
  const { conversationId } = useParams<{ conversationId?: string }>();
  return (
    <div className={cn("grid min-h-[24rem] overflow-hidden bg-card",
      framed ? "h-[min(40rem,calc(100dvh-10rem))] rounded-lg border @2xl:grid-cols-[18rem_1fr]"
        : "h-[calc(100dvh-var(--header-h))] md:h-[calc(100dvh-var(--header-h)-3rem)] md:grid-cols-[20rem_1fr] md:rounded-xl md:border lg:grid-cols-[22rem_1fr]")}>
      <aside aria-label="Inbox" className={cn("min-h-0 flex-col", framed ? "@2xl:border-r" : "md:border-r",
        conversationId ? (framed ? "hidden @2xl:flex" : "hidden md:flex") : "flex")}>
        <ConversationList activeId={conversationId} />
      </aside>
      <section className={cn("min-h-0 min-w-0 flex-col", conversationId ? "flex" : framed ? "hidden @2xl:flex" : "hidden md:flex")}>
        {children}
      </section>
    </div>
  );
}
