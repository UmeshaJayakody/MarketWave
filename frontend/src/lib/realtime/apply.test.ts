import { QueryClient, type InfiniteData } from "@tanstack/react-query";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { chatKeys, chronological, withMessage } from "@/lib/chat/cache";
import { useTypingStore } from "@/lib/chat/typing";
import type { Conversation, Message } from "@/lib/chat/types";
import type { Page } from "@/lib/listings/types";
import { notificationKeys } from "@/lib/notifications/hooks";
import { preorderKeys } from "@/lib/preorders/hooks";
import { applyRealtimeEvent, type RealtimeEffects } from "./apply";
import { websocketUrl } from "./connection";

const ME = "me";
const THEM = "them";
const CONVERSATION = "c1";

const message = (seq: number, senderId = THEM): Message => ({
  id: `m${seq}`, conversationId: CONVERSATION, seq, senderId, clientMessageId: `client-${seq}`, body: `Message ${seq}`,
  sentAt: new Date(Date.UTC(2026, 5, 29, 8, seq)).toISOString(),
});

const conversation: Conversation = {
  id: CONVERSATION, role: "SELLER", ad: { id: "a", slug: "aqua", title: "Toyota Aqua", imageUrl: null, price: 6750000, currency: "LKR", subject: "AD" },
  other: { id: THEM, name: "Nimal", store: false, website: false }, lastSeq: 2, myReadSeq: 1, otherReadSeq: 2, unread: 1,
  otherConnected: true, createdAt: "2026-06-29T08:00:00Z",
};

const pages = (...batches: Message[][]): InfiniteData<Page<Message>, string | null> => ({
  pages: batches.map((items, index) => ({ items, nextCursor: index < batches.length - 1 ? "x" : null })),
  pageParams: batches.map((_, index) => (index === 0 ? null : "x")),
});

describe("message cache", () => {
  it("adds a new message to the newest page once, however often it arrives", () => {
    const data = pages([message(2), message(1)]);
    const once = withMessage(data, message(3));
    expect(withMessage(once, message(3))).toBe(once);
    expect(chronological(once).map((m) => m.seq)).toEqual([1, 2, 3]);
  });

  it("orders older pages before newer ones", () => {
    expect(chronological(pages([message(4), message(3)], [message(2), message(1)])).map((m) => m.seq)).toEqual([1, 2, 3, 4]);
  });
});

describe("applying pushed events", () => {
  let queryClient: QueryClient;
  let effects: RealtimeEffects & { toast: ReturnType<typeof vi.fn<RealtimeEffects["toast"]>> };

  beforeEach(() => {
    queryClient = new QueryClient();
    queryClient.setQueryData(chatKeys.conversation(CONVERSATION), conversation);
    queryClient.setQueryData(chatKeys.messages(CONVERSATION), pages([message(2), message(1)]));
    queryClient.setQueryData(notificationKeys.unread, { count: 2 });
    effects = { me: ME, viewing: () => null, toast: vi.fn<RealtimeEffects["toast"]>() };
    useTypingStore.getState().stopped(CONVERSATION);
  });

  it("a message from the other side updates the thread and unread count, stops typing and toasts", () => {
    useTypingStore.getState().started(CONVERSATION);
    applyRealtimeEvent(queryClient, { type: "message", conversationId: CONVERSATION, message: message(3), unread: 2, otherReadSeq: 3 }, effects);

    expect(chronological(queryClient.getQueryData(chatKeys.messages(CONVERSATION))).map((m) => m.seq)).toEqual([1, 2, 3]);
    expect(queryClient.getQueryData<Conversation>(chatKeys.conversation(CONVERSATION))).toMatchObject({ lastSeq: 3, unread: 2 });
    expect(useTypingStore.getState().typing[CONVERSATION]).toBe(false);
    expect(effects.toast).toHaveBeenCalledWith("New message from Nimal", "Message 3", `/messages/${CONVERSATION}`);
  });

  it("does not toast a message in the conversation on screen, or one of your own", () => {
    applyRealtimeEvent(queryClient, { type: "message", conversationId: CONVERSATION, message: message(3), unread: 0, otherReadSeq: 3 },
      { ...effects, viewing: () => CONVERSATION });
    applyRealtimeEvent(queryClient, { type: "message", conversationId: CONVERSATION, message: message(4, ME), unread: 0, otherReadSeq: 3 }, effects);
    expect(effects.toast).not.toHaveBeenCalled();
  });

  it("read receipts move 'Seen' for the other side, and the unread count for your own devices", () => {
    applyRealtimeEvent(queryClient, { type: "read", conversationId: CONVERSATION, readerId: THEM, readSeq: 5, readerUnread: 0 }, effects);
    expect(queryClient.getQueryData<Conversation>(chatKeys.conversation(CONVERSATION))?.otherReadSeq).toBe(5);

    applyRealtimeEvent(queryClient, { type: "read", conversationId: CONVERSATION, readerId: ME, readSeq: 2, readerUnread: 0 }, effects);
    expect(queryClient.getQueryData<Conversation>(chatKeys.conversation(CONVERSATION))).toMatchObject({ myReadSeq: 2, unread: 0 });
  });

  it("typing shows only for the other side", () => {
    applyRealtimeEvent(queryClient, { type: "typing", conversationId: CONVERSATION, userId: ME }, effects);
    expect(useTypingStore.getState().typing[CONVERSATION]).toBe(false);
    applyRealtimeEvent(queryClient, { type: "typing", conversationId: CONVERSATION, userId: THEM }, effects);
    expect(useTypingStore.getState().typing[CONVERSATION]).toBe(true);
  });

  it("a notification re-counts the bell and toasts", () => {
    applyRealtimeEvent(queryClient, {
      type: "notification", id: "n1", category: "LISTINGS", title: "Your ad is live: Toyota Aqua", body: null,
      link: "/ads/aqua", imageUrl: null, createdAt: "2026-06-29T08:00:00Z",
    }, effects);
    expect(queryClient.getQueryState(notificationKeys.unread)?.isInvalidated).toBe(true);
    expect(effects.toast).toHaveBeenCalledWith("Your ad is live: Toyota Aqua", null, "/ads/aqua");
  });

  it("a reservation notification also re-reads reservations, which have no push of their own", () => {
    queryClient.setQueryData(preorderKeys.detail("p1"), null);
    applyRealtimeEvent(queryClient, {
      type: "notification", id: "n2", category: "RESERVATIONS", title: "New note about Toyota Aqua", body: "Saturday?",
      link: "/preorders/p1", imageUrl: null, createdAt: "2026-07-17T08:00:00Z",
    }, effects);
    expect(queryClient.getQueryState(preorderKeys.detail("p1"))?.isInvalidated).toBe(true);
  });
});

describe("websocketUrl", () => {
  it("swaps the scheme and appends the hub path", () => {
    expect(websocketUrl("http://localhost:8080")).toBe("ws://localhost:8080/ws");
    expect(websocketUrl("https://api.marketwave.lk/")).toBe("wss://api.marketwave.lk/ws");
  });
});
