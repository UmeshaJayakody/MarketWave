import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { Page } from "@/lib/listings/types";
import type { Conversation, ConversationSummary, Message } from "./types";

export const chatApi = {
  /** Ask about an ad: opens the conversation, or adds to the one you already have about it. */
  start: (adId: string, body: string, clientMessageId: string) =>
    api<{ conversation: Conversation; message: Message }>("/api/v1/chat/conversations", {
      method: "POST",
      body: { adId, body, clientMessageId },
    }),
  /** Ask the owner of a vehicle for rent about it. */
  startAboutRental: (rentalId: string, body: string, clientMessageId: string) =>
    api<{ conversation: Conversation; message: Message }>("/api/v1/chat/conversations", {
      method: "POST",
      body: { rentalId, body, clientMessageId },
    }),
  /** Ask a trip bus's operator about it. */
  startAboutTripBus: (tripBusId: string, body: string, clientMessageId: string) =>
    api<{ conversation: Conversation; message: Message }>("/api/v1/chat/conversations", {
      method: "POST",
      body: { tripBusId, body, clientMessageId },
    }),
  inbox: (cursor?: string | null) => api<Page<ConversationSummary>>(`/api/v1/chat/conversations${query({ cursor, limit: 20 })}`),
  get: (id: string) => api<Conversation>(`/api/v1/chat/conversations/${id}`),
  /** null when the buyer has not asked about this ad yet (204). */
  forAd: async (adId: string) =>
    (await api<ConversationSummary | undefined>(`/api/v1/chat/conversations/by-ad/${adId}`)) ?? null,
  /** Newest first; pass the previous page's nextCursor for older messages. */
  messages: (id: string, before?: string | null) =>
    api<Page<Message>>(`/api/v1/chat/conversations/${id}/messages${query({ before, limit: 30 })}`),
  send: (id: string, body: string, clientMessageId: string) =>
    api<Message>(`/api/v1/chat/conversations/${id}/messages`, { method: "POST", body: { body, clientMessageId } }),
  read: (id: string, upToSeq?: number) =>
    api<{ conversationId: string; readSeq: number; unread: number }>(`/api/v1/chat/conversations/${id}/read`, {
      method: "POST",
      body: { upToSeq },
    }),
  unread: () => api<{ conversations: number }>("/api/v1/chat/unread"),
};
