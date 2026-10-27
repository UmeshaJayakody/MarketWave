import type { InfiniteData, QueryClient } from "@tanstack/react-query";
import type { Page } from "@/lib/listings/types";
import type { Conversation, Message } from "./types";

export const chatKeys = {
  all: ["chat"] as const,
  unread: ["chat", "unread"] as const,
  inbox: ["chat", "inbox"] as const,
  conversation: (id: string) => ["chat", "conversation", id] as const,
  messages: (id: string) => ["chat", "messages", id] as const,
  forAd: (adId: string) => ["chat", "for-ad", adId] as const,
};

type MessagePages = InfiniteData<Page<Message>, string | null>;

/**
 * Adds a message to a loaded conversation (pages are newest first), unless it is already
 * there: the same message can arrive both as the HTTP response and as a push.
 */
export function withMessage(data: MessagePages | undefined, message: Message): MessagePages | undefined {
  if (!data || data.pages.length === 0) return data;
  if (data.pages.some((page) => page.items.some((item) => item.id === message.id))) return data;
  const [newest, ...older] = data.pages;
  const items = [...newest.items, message].sort((a, b) => b.seq - a.seq);
  return { ...data, pages: [{ ...newest, items }, ...older] };
}

/** Oldest first, for display. */
export function chronological(data: { pages: Page<Message>[] } | undefined): Message[] {
  return (data?.pages ?? []).flatMap((page) => page.items).sort((a, b) => a.seq - b.seq);
}

export function addMessage(queryClient: QueryClient, message: Message) {
  queryClient.setQueryData<MessagePages>(chatKeys.messages(message.conversationId), (data) => withMessage(data, message));
  queryClient.setQueryData<Conversation>(chatKeys.conversation(message.conversationId), (conversation) =>
    conversation ? { ...conversation, lastSeq: Math.max(conversation.lastSeq, message.seq) } : conversation,
  );
}

export function updateConversation(queryClient: QueryClient, id: string, change: Partial<Conversation>) {
  queryClient.setQueryData<Conversation>(chatKeys.conversation(id), (conversation) =>
    conversation ? { ...conversation, ...change } : conversation,
  );
}

/** The inbox order and unread badges changed: reload them (cheap single-row reads on the server). */
export function refreshInbox(queryClient: QueryClient) {
  void queryClient.invalidateQueries({ queryKey: chatKeys.inbox });
  void queryClient.invalidateQueries({ queryKey: chatKeys.unread });
}
