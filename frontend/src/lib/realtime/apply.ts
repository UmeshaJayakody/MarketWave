import type { InfiniteData, QueryClient } from "@tanstack/react-query";
import { addMessage, chatKeys, refreshInbox, updateConversation } from "@/lib/chat/cache";
import type { Conversation, ConversationSummary } from "@/lib/chat/types";
import { useTypingStore } from "@/lib/chat/typing";
import type { Page } from "@/lib/listings/types";
import { notificationKeys } from "@/lib/notifications/hooks";
import { preorderKeys } from "@/lib/preorders/hooks";
import { wantedKeys } from "@/lib/wanted/hooks";
import type { RealtimeEvent } from "./events";

export interface RealtimeEffects {
  me: string;
  /** The conversation on screen, if any: no toast for messages the user is looking at. */
  viewing: () => string | null;
  toast: (title: string, description: string | null, link: string | null) => void;
  /** Where a conversation opens: /messages/{id} on MarketWave, /account/messages/{id} on a dealer's site. */
  conversationPath?: (id: string) => string;
}

/** The name to show for a conversation's other side, from whatever is already cached. */
function otherName(queryClient: QueryClient, conversationId: string): string | null {
  const conversation = queryClient.getQueryData<Conversation>(chatKeys.conversation(conversationId));
  if (conversation) return conversation.other.name;
  const inbox = queryClient.getQueryData<InfiniteData<Page<ConversationSummary>>>(chatKeys.inbox);
  return inbox?.pages.flatMap((page) => page.items).find((item) => item.id === conversationId)?.other.name ?? null;
}

/** Folds one pushed event into the query cache (and the typing indicator), and toasts when useful. */
export function applyRealtimeEvent(queryClient: QueryClient, event: RealtimeEvent, effects: RealtimeEffects) {
  switch (event.type) {
    case "message": {
      const { conversationId, message } = event;
      addMessage(queryClient, message);
      if (message.senderId === effects.me) {
        updateConversation(queryClient, conversationId, { otherReadSeq: event.otherReadSeq });
      } else {
        updateConversation(queryClient, conversationId, { unread: event.unread, otherReadSeq: event.otherReadSeq });
        useTypingStore.getState().stopped(conversationId);
        if (effects.viewing() !== conversationId) {
          const name = otherName(queryClient, conversationId);
          effects.toast(name ? `New message from ${name}` : "New message", message.body, effects.conversationPath?.(conversationId) ?? `/messages/${conversationId}`);
        }
      }
      refreshInbox(queryClient);
      return;
    }
    case "read":
      if (event.readerId === effects.me) {
        updateConversation(queryClient, event.conversationId, { myReadSeq: event.readSeq, unread: event.readerUnread });
        refreshInbox(queryClient);
      } else {
        updateConversation(queryClient, event.conversationId, { otherReadSeq: event.readSeq });
      }
      return;
    case "typing":
      if (event.userId !== effects.me) useTypingStore.getState().started(event.conversationId);
      return;
    case "notification":
      // Re-count rather than add one: the count may have been loaded after this notification
      // was stored but before its push arrived, and would then count it twice.
      void queryClient.invalidateQueries({ queryKey: notificationKeys.all });
      // Reservations and wanted requests have no push of their own: their notification is the signal to re-read them.
      // "/preorders/..." on MarketWave, "/account/preorders/..." on a dealer's site.
      if (event.link?.includes("/preorders/")) void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      if (event.link?.startsWith("/wanted/")) void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      effects.toast(event.title, event.body, event.link);
      return;
  }
}
