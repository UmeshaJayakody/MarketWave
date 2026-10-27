import type { Message } from "@/lib/chat/types";

/** What chat-service's WebSocket hub pushes to /user/queue/events. */
export type RealtimeEvent =
  | {
      type: "message";
      conversationId: string;
      message: Message;
      /** The receiving user's unread count in this conversation afterwards. */
      unread: number;
      /** How far the other side has read. */
      otherReadSeq: number;
    }
  | { type: "read"; conversationId: string; readerId: string; readSeq: number; readerUnread: number }
  | { type: "typing"; conversationId: string; userId: string }
  | {
      type: "notification";
      id: string;
      category: string;
      title: string;
      body: string | null;
      link: string | null;
      imageUrl: string | null;
      createdAt: string;
    };

export function parseRealtimeEvent(body: string): RealtimeEvent | null {
  try {
    const event = JSON.parse(body) as RealtimeEvent;
    return typeof event?.type === "string" ? event : null;
  } catch {
    return null;
  }
}
