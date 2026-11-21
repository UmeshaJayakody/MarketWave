"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { assistantApi } from "./api";
import { askAssistant } from "./stream";
import type { ChatMessage } from "./types";

/** The longest question (the service's limit). */
export const MAX_QUESTION = 1000;

interface AssistantState {
  open: boolean;
  conversationId: string | null;
  title: string | null;
  messages: ChatMessage[];
  busy: boolean;
  /** Why the last question was turned away (the daily limit, a bad question); cleared by the next. */
  refusal: string | null;
  remainingToday: number | null;
  setOpen: (open: boolean) => void;
  ask: (question: string) => Promise<void>;
  stop: () => void;
  newChat: () => void;
  /** A signed-in visitor's past chat, read back from the service. */
  openChat: (id: string) => Promise<void>;
}

let controller: AbortController | null = null;
const localId = () => (typeof crypto !== "undefined" && "randomUUID" in crypto ? crypto.randomUUID() : String(Math.random()));

/**
 * Ask MarketWave's chat, open on any page. The current chat is kept in this tab (session
 * storage), so changing page or reloading doesn't lose it; the service keeps it too (a day
 * anonymously, 90 days for an account).
 */
export const useAssistant = create<AssistantState>()(persist((set, get) => ({
  open: false,
  conversationId: null,
  title: null,
  messages: [],
  busy: false,
  refusal: null,
  remainingToday: null,

  setOpen: (open) => set({ open }),

  ask: async (raw) => {
    const question = raw.trim();
    if (!question || get().busy) return;
    const answerId = localId();
    set((state) => ({
      busy: true,
      refusal: null,
      messages: [...state.messages,
        { id: localId(), role: "user", text: question, cards: [], state: "done" },
        { id: answerId, role: "assistant", text: "", cards: [], state: "streaming" }],
    }));
    const update = (change: (message: ChatMessage) => ChatMessage) =>
      set((state) => ({ messages: state.messages.map((m) => (m.id === answerId ? change(m) : m)) }));

    controller = new AbortController();
    try {
      await askAssistant({
        question,
        conversationId: get().conversationId,
        signal: controller.signal,
        onEvent: (event) => {
          switch (event.event) {
            case "conversation":
              set({ conversationId: event.data.id, title: get().title ?? event.data.title });
              break;
            case "text":
              update((m) => ({ ...m, text: m.text + event.data.text }));
              break;
            case "card":
              update((m) => ({ ...m, cards: [...m.cards, event.data] }));
              break;
            case "done":
              update((m) => ({ ...m, state: event.data.offline ? "offline" : "done" }));
              set({ remainingToday: event.data.remainingToday });
              break;
            case "error":
              update((m) => ({ ...m, text: m.text || event.data.message, state: "failed" }));
              break;
          }
        },
      });
      update((m) => (m.state === "streaming" ? { ...m, state: m.text ? "done" : "failed" } : m));
      update((m) => (!m.text.trim() && m.cards.length === 0
        ? { ...m, text: "No answer this time. Try asking another way.", state: "failed" } : m));
    } catch (error) {
      if (error instanceof DOMException && error.name === "AbortError") {
        update((m) => ({ ...m, state: m.text ? "done" : "failed", text: m.text || "Stopped." }));
      } else if (isApiError(error) && error.status !== 500) {
        // Turned away before answering: take the question back out, and say why.
        set((state) => ({ messages: state.messages.slice(0, -2), refusal: errorMessage(error) }));
        if (error.status === 404) set({ conversationId: null, title: null });
      } else {
        update((m) => ({ ...m, text: m.text || "The assistant couldn't be reached. Please try again.", state: "failed" }));
      }
    } finally {
      controller = null;
      set({ busy: false });
    }
  },

  stop: () => controller?.abort(),

  newChat: () => {
    controller?.abort();
    set({ conversationId: null, title: null, messages: [], refusal: null });
  },

  openChat: async (id) => {
    controller?.abort();
    const chat = await assistantApi.conversation(id);
    set({
      conversationId: chat.id,
      title: chat.title,
      refusal: null,
      messages: chat.messages.map((m) => ({
        id: m.id, role: m.role === "USER" ? "user" : "assistant", text: m.text, cards: m.cards, state: "done",
      })),
    });
  },
}), {
  name: "marketwave-assistant",
  storage: createJSONStorage(() => sessionStorage),
  partialize: (state) => ({
    conversationId: state.conversationId,
    title: state.title,
    // An answer interrupted by a reload is kept as it stood.
    messages: state.messages.map((m) => (m.state === "streaming" ? { ...m, state: "failed" as const } : m)),
  }),
  skipHydration: true,
}));
