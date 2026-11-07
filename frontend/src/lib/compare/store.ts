"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import type { TrayItem } from "./types";

/** How many vehicles the tray holds: a comparison is of two. */
export const TRAY_SIZE = 2;

interface CompareTray {
  items: TrayItem[];
  /** "full" when two are already chosen; "already" when this one is. */
  add: (item: TrayItem) => "added" | "already" | "full";
  remove: (id: string) => void;
  clear: () => void;
}

/**
 * The compare tray: up to two vehicles, kept in this browser (no account needed), on every
 * marketplace page until they're compared or cleared. It's read from storage after the page
 * mounts (see CompareTray), so the server's render and the browser's first one match.
 */
export const useCompareTray = create<CompareTray>()(persist((set, get) => ({
  items: [],
  add: (item) => {
    const items = get().items;
    if (items.some((chosen) => chosen.id === item.id)) return "already";
    if (items.length >= TRAY_SIZE) return "full";
    set({ items: [...items, item] });
    return "added";
  },
  remove: (id) => set({ items: get().items.filter((item) => item.id !== id) }),
  clear: () => set({ items: [] }),
}), {
  name: "marketwave-compare",
  storage: createJSONStorage(() => localStorage),
  partialize: (state) => ({ items: state.items }),
  skipHydration: true,
}));
