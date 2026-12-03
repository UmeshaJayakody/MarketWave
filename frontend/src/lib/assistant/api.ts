import { api } from "@/lib/api/client";
import { visitorId } from "./stream";
import type { AssistantStatus, ConversationSummary, ConversationView } from "./types";

export const assistantApi = {
  status: () => api<AssistantStatus>("/api/v1/assistant/status", { headers: { "X-Assistant-Visitor": visitorId() } }),
  /** A signed-in visitor's chats, latest first. */
  history: () => api<ConversationSummary[]>("/api/v1/assistant/conversations"),
  conversation: (id: string) => api<ConversationView>(`/api/v1/assistant/conversations/${id}`),
  remove: (id: string) => api<void>(`/api/v1/assistant/conversations/${id}`, { method: "DELETE" }),
};

export const assistantKeys = {
  status: ["assistant", "status"] as const,
  history: ["assistant", "history"] as const,
};
