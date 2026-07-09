"use client";

import { MessageSquareIcon, StoreIcon } from "lucide-react";
import Link from "next/link";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { inboxTime } from "@/lib/chat/format";
import { useInbox } from "@/lib/chat/hooks";
import { useIsTyping } from "@/lib/chat/typing";
import type { ConversationSummary } from "@/lib/chat/types";
import { cn } from "@/lib/utils";

function Row({ conversation, active }: { conversation: ConversationSummary; active: boolean }) {
  const typing = useIsTyping(conversation.id);
  const unread = conversation.unread > 0;
  return (
    <Link
      href={`/messages/${conversation.id}`}
      aria-current={active ? "page" : undefined}
      className={cn("flex gap-3 border-b px-4 py-3 transition hover:bg-muted/60", active && "bg-primary/5")}
    >
      <Avatar name={conversation.other.name} className="size-11" />
      <span className="min-w-0 flex-1">
        <span className="flex items-baseline gap-2">
          <span className={cn("flex min-w-0 items-center gap-1 truncate", unread ? "font-semibold" : "font-medium")}>
            {conversation.other.store && <StoreIcon className="size-3.5 shrink-0 text-primary" aria-label="Dealer" />}
            <span className="truncate">{conversation.other.name}</span>
          </span>
          <span className="ml-auto shrink-0 text-xs text-muted-foreground">{inboxTime(conversation.lastMessageAt)}</span>
        </span>
        <span className="block truncate text-xs text-muted-foreground">{conversation.ad.title}</span>
        <span className="flex items-center gap-2">
          <span className={cn("min-w-0 flex-1 truncate text-sm", unread ? "text-foreground" : "text-muted-foreground")}>
            {typing ? (
              <span className="text-primary">typing…</span>
            ) : (
              <>
                {conversation.lastMessageMine && "You: "}
                {conversation.lastMessagePreview}
              </>
            )}
          </span>
          {unread && (
            <span className="flex h-5 min-w-5 shrink-0 items-center justify-center rounded-full bg-primary px-1.5 text-xs font-semibold text-primary-foreground">
              {conversation.unread}
            </span>
          )}
        </span>
      </span>
    </Link>
  );
}

export function ConversationList({ activeId }: { activeId?: string }) {
  const inbox = useInbox();
  const conversations = inbox.data?.pages.flatMap((page) => page.items) ?? [];

  return (
    <>
      <h1 className="border-b px-4 py-3 text-lg font-semibold">Messages</h1>
      <div className="min-h-0 flex-1 overflow-y-auto">
        {inbox.isPending ? (
          <div className="flex flex-col gap-3 p-4">
            {[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-14" />)}
          </div>
        ) : conversations.length === 0 ? (
          <div className="flex flex-col items-center gap-3 px-6 py-16 text-center text-sm text-muted-foreground">
            <MessageSquareIcon className="size-8" />
            <p>No messages yet. Found a vehicle you like? Ask the seller from its page.</p>
            <Button asChild variant="outline" size="sm">
              <Link href="/vehicles">Browse vehicles</Link>
            </Button>
          </div>
        ) : (
          <nav aria-label="Conversations">
            {conversations.map((conversation) => (
              <Row key={conversation.id} conversation={conversation} active={conversation.id === activeId} />
            ))}
            {inbox.hasNextPage && (
              <div className="p-3 text-center">
                <Button variant="ghost" size="sm" onClick={() => inbox.fetchNextPage()} disabled={inbox.isFetchingNextPage}>
                  {inbox.isFetchingNextPage ? "Loading..." : "Show older conversations"}
                </Button>
              </div>
            )}
          </nav>
        )}
      </div>
    </>
  );
}
