"use client";

import { useParams } from "next/navigation";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";
import { ConversationList } from "./conversation-list";

/**
 * Inbox and open conversation side by side; on phones, one at a time (the list at
 * /messages, the conversation at /messages/{id}).
 */
export function MessagesShell({ children }: { children: ReactNode }) {
  const { conversationId } = useParams<{ conversationId?: string }>();
  return (
    <div className="grid h-[calc(100dvh-7rem)] min-h-[28rem] overflow-hidden rounded-xl border bg-card md:grid-cols-[20rem_1fr] lg:grid-cols-[22rem_1fr]">
      <aside aria-label="Inbox" className={cn("min-h-0 flex-col border-r", conversationId ? "hidden md:flex" : "flex")}>
        <ConversationList activeId={conversationId} />
      </aside>
      <section className={cn("min-h-0 min-w-0 flex-col", conversationId ? "flex" : "hidden md:flex")}>{children}</section>
    </div>
  );
}
