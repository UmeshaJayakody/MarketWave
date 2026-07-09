import { create } from "zustand";

const SHOWN_FOR_MS = 4_000;
const timers = new Map<string, ReturnType<typeof setTimeout>>();

interface TypingState {
  /** Conversations where the other side is typing right now. */
  typing: Record<string, boolean>;
  started: (conversationId: string) => void;
  stopped: (conversationId: string) => void;
}

/** "Nimal is typing…": shown for a few seconds after each typing signal. */
export const useTypingStore = create<TypingState>((set) => ({
  typing: {},
  started: (conversationId) => {
    clearTimeout(timers.get(conversationId));
    timers.set(conversationId, setTimeout(() => useTypingStore.getState().stopped(conversationId), SHOWN_FOR_MS));
    set((state) => ({ typing: { ...state.typing, [conversationId]: true } }));
  },
  stopped: (conversationId) => {
    clearTimeout(timers.get(conversationId));
    timers.delete(conversationId);
    set((state) => ({ typing: { ...state.typing, [conversationId]: false } }));
  },
}));

export const useIsTyping = (conversationId: string) => useTypingStore((state) => state.typing[conversationId] ?? false);
