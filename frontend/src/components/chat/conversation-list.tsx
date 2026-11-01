"use client";

import { MessageSquareIcon, StoreIcon } from "lucide-react";
import Link from "next/link";
import { WebsiteTag } from "@/components/sites/website-tag";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryError } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { inboxTime } from "@/lib/chat/format";
import { useInbox } from "@/lib/chat/hooks";
import { useIsTyping } from "@/lib/chat/typing";
import { usePaths } from "@/lib/sites/customer";
import type { ConversationSummary } from "@/lib/chat/types";
import { cn } from "@/lib/utils";

function Row({ conversation, active }: { conversation: ConversationSummary; active: boolean }) {
  const typing = useIsTyping(conversation.id);
  const unread = conversation.unread > 0;
  const paths = usePaths();
  return (
    <Link
      href={paths.conversation(conversation.id)}
      aria-current={active ? "page" : undefined}
      className={cn("relative flex gap-3 border-b px-4 py-3 transition-colors hover:bg-subtle", active && "bg-subtle before:absolute before:inset-y-0 before:left-0 before:w-0.5 before:bg-primary")}
    >
      <Avatar name={conversation.other.name} className="size-11" />
      <span className="min-w-0 flex-1">
        <span className="flex items-baseline gap-2">
          <span className={cn("flex min-w-0 items-center gap-1 truncate", unread ? "font-semibold" : "font-medium")}>
            {conversation.other.store && <StoreIcon className="size-3.5 shrink-0 text-primary" aria-label="Dealer" />}
            <span className="truncate">{conversation.other.name}</span>
            {conversation.other.website && <WebsiteTag />}
          </span>
          <span className="ml-auto shrink-0 text-xs text-muted-foreground">{inboxTime(conversation.lastMessageAt)}</span>
        </span>
        <span className="block truncate text-xs text-muted-foreground">
          {conversation.ad.subject === "RENTAL" && <span className="font-medium text-foreground">Rental · </span>}
          {conversation.ad.subject === "TRIP" && <span className="font-medium text-foreground">Trip · </span>}
          {conversation.ad.title}
        </span>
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
            <span className="flex h-5 min-w-5 shrink-0 items-center justify-center rounded-pill bg-primary px-1.5 text-xs font-semibold text-primary-foreground">
              {conversation.unread}
            </span>
          )}
        </span>
      </span>
    </Link>
  );
}

export function ConversationList({ activeId }: { activeId?: string }) {
  const paths = usePaths();
  const inbox = useInbox();
  const conversations = inbox.data?.pages.flatMap((page) => page.items) ?? [];

  return (
    <>
      <h1 className="heading border-b px-4 py-3">Messages</h1>
      <div className="min-h-0 flex-1 overflow-y-auto">
        {inbox.isPending ? (
          <div className="flex flex-col gap-3 p-4" aria-busy>
            {[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-14" />)}
          </div>
        ) : inbox.isError ? (
          <div className="p-4">
            <QueryError error={inbox.error} retry={() => void inbox.refetch()} retrying={inbox.isFetching} />
          </div>
        ) : conversations.length === 0 ? (
          <div className="p-4">
            <EmptyState icon={<MessageSquareIcon />} title="No messages yet"
              action={<Button asChild variant="outline" size="sm"><Link href={paths.browse}>Browse vehicles</Link></Button>}>
              Found a vehicle you like? Ask the seller from its page.
            </EmptyState>
          </div>
        ) : (
          <nav aria-label="Conversations">
            {conversations.map((conversation) => (
              <Row key={conversation.id} conversation={conversation} active={conversation.id === activeId} />
            ))}
            {inbox.hasNextPage && (
              <div className="p-3 text-center">
                <Button variant="ghost" size="sm" onClick={() => inbox.fetchNextPage()} pending={inbox.isFetchingNextPage}>
                  Show older conversations
                </Button>
              </div>
            )}
          </nav>
        )}
      </div>
    </>
  );
}
