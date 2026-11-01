"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ArrowLeftIcon, CheckCheckIcon, CheckIcon, RotateCwIcon, StoreIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { Fragment, useEffect, useState } from "react";
import { toast } from "sonner";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { Price } from "@/components/ui/price";
import { QueryError } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { chatApi } from "@/lib/chat/api";
import { addMessage, chronological, refreshInbox, updateConversation } from "@/lib/chat/cache";
import { dayLabel, messageTime, sameDay } from "@/lib/chat/format";
import { useConversation, useMessages } from "@/lib/chat/hooks";
import { useIsTyping } from "@/lib/chat/typing";
import type { Conversation, Message, PendingMessage } from "@/lib/chat/types";
import { uuid } from "@/lib/uuid";
import { WebsiteTag } from "@/components/sites/website-tag";
import { usePaths } from "@/lib/sites/customer";
import { ChatBubble } from "./chat-bubble";
import { Composer } from "./composer";

function Header({ conversation }: { conversation: Conversation }) {
  const typing = useIsTyping(conversation.id);
  const paths = usePaths();
  const { ad, other } = conversation;
  return (
    <header className="flex flex-col gap-3 border-b px-4 py-3">
      <div className="flex items-center gap-3">
        <Button variant="ghost" size="icon" asChild className="md:hidden">
          <Link href={paths.messages} aria-label="All conversations">
            <ArrowLeftIcon />
          </Link>
        </Button>
        <Avatar name={other.name} />
        <div className="min-w-0">
          <h2 className="flex items-center gap-1 truncate font-semibold">
            {other.store && <StoreIcon className="size-4 shrink-0 text-primary" aria-label="Dealer" />}
            <span className="truncate">{other.name}</span>
            {other.website && <WebsiteTag />}
          </h2>
          <p className="text-xs text-muted-foreground" aria-live="polite">
            {typing ? (
              <span className="text-primary">typing…</span>
            ) : conversation.otherConnected ? (
              <span className="flex items-center gap-1"><span className="size-2 rounded-full bg-success" /> Online</span>
            ) : (
              ad.subject === "RENTAL" ? (conversation.role === "BUYER" ? "Owner" : "Wants to rent")
                : ad.subject === "TRIP" ? (conversation.role === "BUYER" ? "Bus operator" : "Planning a trip")
                : conversation.role === "BUYER" ? "Seller" : "Interested buyer"
            )}
          </p>
        </div>
      </div>
      <Link href={ad.subject === "RENTAL" ? `/rentals/${ad.slug}` : ad.subject === "TRIP" ? `/trips/buses/${ad.slug}` : paths.ad(ad.slug)} className="flex items-center gap-3 rounded-lg border bg-subtle p-2 transition-colors hover:border-foreground/40">
        {ad.imageUrl ? (
          <Image src={ad.imageUrl} alt="" width={56} height={42} unoptimized className="h-[42px] w-14 rounded object-cover" />
        ) : (
          <span className="h-[42px] w-14 rounded bg-muted" />
        )}
        <span className="min-w-0">
          <span className="block truncate text-sm font-medium">{ad.title}</span>
          {ad.price != null && ad.currency && (
            <span className="flex items-baseline gap-1">
              <Price amount={ad.price} currency={ad.currency} size="sm" />
              {ad.subject === "RENTAL" && <span className="text-xs text-muted-foreground">a day</span>}
              {ad.subject === "TRIP" && <span className="text-xs text-muted-foreground">a km</span>}
            </span>
          )}
        </span>
      </Link>
    </header>
  );
}

function Messages({ me, conversation, messages, pending, onRetry }: {
  me: string;
  conversation: Conversation;
  messages: Message[];
  pending: PendingMessage[];
  onRetry: (message: PendingMessage) => void;
}) {
  const typing = useIsTyping(conversation.id);
  const lastMine = messages.findLast((message) => message.senderId === me);

  return (
    <div className="flex flex-col gap-1.5 px-4 py-4">
      {messages.map((message, index) => {
        const mine = message.senderId === me;
        const previous = messages[index - 1];
        return (
          <Fragment key={message.id}>
            {(!previous || !sameDay(previous.sentAt, message.sentAt)) && (
              <p className="py-2 text-center text-xs font-medium text-muted-foreground">{dayLabel(message.sentAt)}</p>
            )}
            <ChatBubble mine={mine} time={messageTime(message.sentAt)}>{message.body}</ChatBubble>
            {message === lastMine && pending.length === 0 && (
              <p className="flex items-center justify-end gap-1 text-xs text-muted-foreground">
                {conversation.otherReadSeq >= message.seq ? <><CheckCheckIcon className="size-3.5 text-primary" /> Seen</> : <><CheckIcon className="size-3.5" /> Sent</>}
              </p>
            )}
          </Fragment>
        );
      })}
      {pending.map((message) => (
        <Fragment key={message.clientMessageId}>
          <ChatBubble mine failed={message.status === "failed"}>{message.body}</ChatBubble>
          <p className="flex items-center justify-end gap-1 text-xs text-muted-foreground">
            {message.status === "sending" ? (
              "Sending…"
            ) : (
              <button type="button" onClick={() => onRetry(message)} className="flex items-center gap-1 font-medium text-destructive hover:underline">
                <RotateCwIcon className="size-3" /> Not sent. Tap to retry
              </button>
            )}
          </p>
        </Fragment>
      ))}
      {typing && (
        <div className="flex">
          <span className="flex gap-1 rounded-2xl rounded-bl-md bg-muted px-3.5 py-3" aria-label={`${conversation.other.name} is typing`}>
            {[0, 1, 2].map((dot) => (
              <span key={dot} className="size-1.5 animate-bounce rounded-full bg-muted-foreground" style={{ animationDelay: `${dot * 150}ms` }} />
            ))}
          </span>
        </div>
      )}
    </div>
  );
}

/**
 * One conversation. Sent messages show at once and are replaced by the stored copy when the
 * server confirms; a failed send keeps its ID, so retrying cannot post it twice. What the
 * other side writes arrives over the WebSocket, and is marked read while the tab is visible.
 */
export function ConversationThread() {
  const { conversationId: id } = useParams<{ conversationId: string }>();
  const paths = usePaths();
  const me = useAuthStore((state) => state.user?.id ?? "");
  const queryClient = useQueryClient();
  const conversation = useConversation(id);
  const history = useMessages(id);
  const [pending, setPending] = useState<PendingMessage[]>([]);

  const messages = chronological(history.data);
  const waiting = pending.filter((item) => !messages.some((message) => message.clientMessageId === item.clientMessageId));
  const lastFromOther = messages.findLast((message) => message.senderId !== me)?.seq ?? 0;
  const myReadSeq = conversation.data?.myReadSeq ?? 0;

  useEffect(() => {
    if (lastFromOther <= myReadSeq) return;
    const read = () => {
      if (document.visibilityState !== "visible") return;
      chatApi.read(id, lastFromOther)
        .then((state) => {
          updateConversation(queryClient, id, { myReadSeq: state.readSeq, unread: state.unread });
          refreshInbox(queryClient);
        })
        .catch(() => undefined);
    };
    read();
    document.addEventListener("visibilitychange", read);
    return () => document.removeEventListener("visibilitychange", read);
  }, [id, lastFromOther, myReadSeq, queryClient]);

  const send = async (body: string, clientMessageId = uuid()) => {
    setPending((items) => [...items.filter((item) => item.clientMessageId !== clientMessageId), { clientMessageId, body, status: "sending" }]);
    try {
      addMessage(queryClient, await chatApi.send(id, body, clientMessageId));
      refreshInbox(queryClient);
      setPending((items) => items.filter((item) => item.clientMessageId !== clientMessageId));
    } catch (error) {
      setPending((items) => items.map((item) => (item.clientMessageId === clientMessageId ? { ...item, status: "failed" } : item)));
      toast.error(errorMessage(error));
    }
  };

  if (conversation.isError && isApiError(conversation.error) && conversation.error.status === 404) {
    return (
      <div className="flex flex-1 flex-col items-center justify-center p-6">
        <EmptyState className="w-full max-w-sm" title="This conversation could not be found"
          action={<Button asChild variant="outline" size="sm"><Link href={paths.messages}>Back to messages</Link></Button>}>
          It may have been with an ad that has since been removed.
        </EmptyState>
      </div>
    );
  }
  const failed = conversation.isError ? conversation : history.isError ? history : null;
  if (failed) {
    return (
      <div className="flex flex-1 flex-col justify-center p-6">
        <QueryError error={failed.error} retry={() => void failed.refetch()} retrying={failed.isFetching} />
      </div>
    );
  }
  if (!conversation.data || history.isPending) {
    return (
      <div className="flex flex-1 flex-col gap-4 p-4">
        <Skeleton className="h-24" />
        <Skeleton className="ml-auto h-10 w-2/3" />
        <Skeleton className="h-10 w-1/2" />
      </div>
    );
  }

  return (
    <>
      <Header conversation={conversation.data} />
      {/* Column-reverse keeps the view pinned to the newest message as messages arrive. */}
      <div role="log" aria-label="Messages" className="flex min-h-0 flex-1 flex-col-reverse overflow-y-auto">
        <div>
          {history.hasNextPage && (
            <div className="pt-3 text-center">
              <Button variant="ghost" size="sm" onClick={() => history.fetchNextPage()} pending={history.isFetchingNextPage}>
                Load earlier messages
              </Button>
            </div>
          )}
          <Messages me={me} conversation={conversation.data} messages={messages} pending={waiting}
            onRetry={(message) => send(message.body, message.clientMessageId)} />
        </div>
      </div>
      <Composer conversationId={id} onSend={(body) => void send(body)} />
    </>
  );
}
