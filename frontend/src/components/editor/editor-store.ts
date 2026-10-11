"use client";

import { create } from "zustand";
import { emptyHistory, execute, redo, undo, type Command, type History } from "@/lib/sites/commands";
import type { DraftView, PublicStore, SiteDocument, StoreRole } from "@/lib/sites/types";

export type Device = "desktop" | "tablet" | "mobile";
/** The customer's pages a dealer words and previews (sign-in, sign-up, the account's top). */
export type CustomerPage = "signIn" | "signUp" | "area";
export type SaveState = "saved" | "dirty" | "saving" | "error" | "conflict";

interface EditorState {
  storeId: string;
  handle: string;
  role: StoreRole;
  store: PublicStore | null;
  document: SiteDocument | null;
  /** The draft version the server last confirmed; sent as If-Match. */
  version: number;
  publishedVersion: number | null;
  publishedAt: string | null;
  /** Bumped on every change; the autosave compares it with the last saved one. */
  revision: number;
  savedRevision: number;
  failedRevision: number;
  history: History;
  pageIndex: number;
  /** A customer page on screen instead of one of the site's pages. */
  customerPage: CustomerPage | null;
  selectedBlockId: string | null;
  device: Device;
  saveState: SaveState;
  error: string | null;

  init(draft: DraftView, store: PublicStore, role: StoreRole): void;
  run(command: Command, persistedVersion?: number): void;
  undo(): void;
  redo(): void;
  setPage(index: number): void;
  showCustomerPage(page: CustomerPage): void;
  select(blockId: string | null): void;
  setDevice(device: Device): void;
  setSaving(): void;
  saved(version: number, revision: number): void;
  saveFailed(state: "error" | "conflict", error: string, revision: number): void;
  /** After publish or restore: the server's draft is the truth again. */
  loadDraft(draft: DraftView, resetHistory: boolean): void;
}

export const useEditor = create<EditorState>((set, get) => ({
  storeId: "",
  handle: "",
  role: "EDITOR",
  store: null,
  document: null,
  version: 0,
  publishedVersion: null,
  publishedAt: null,
  revision: 0,
  savedRevision: 0,
  failedRevision: -1,
  history: emptyHistory(),
  pageIndex: 0,
  customerPage: null,
  selectedBlockId: null,
  device: "desktop",
  saveState: "saved",
  error: null,

  init: (draft, store, role) =>
    set({
      storeId: draft.storeId, handle: draft.handle, role, store, document: draft.document, version: draft.version,
      publishedVersion: draft.publishedVersion, publishedAt: draft.publishedAt, revision: 0, savedRevision: 0,
      failedRevision: -1, history: emptyHistory(), pageIndex: 0, customerPage: null, selectedBlockId: null, saveState: "saved",
      error: null,
    }),

  run: (command, persistedVersion) => {
    const { document, history, revision } = get();
    if (!document) return;
    const next = execute(history, document, command);
    const nextRevision = revision + 1;
    set(persistedVersion === undefined
      ? { ...next, revision: nextRevision, saveState: get().saveState === "conflict" ? "conflict" : "dirty" }
      : { ...next, revision: nextRevision, savedRevision: nextRevision, version: persistedVersion, saveState: "saved", error: null });
  },

  undo: () => {
    const { document, history, revision } = get();
    const next = document && undo(history, document);
    if (next) set({ ...next, revision: revision + 1, saveState: "dirty", selectedBlockId: null });
  },

  redo: () => {
    const { document, history, revision } = get();
    const next = document && redo(history, document);
    if (next) set({ ...next, revision: revision + 1, saveState: "dirty" });
  },

  setPage: (pageIndex) => set({ pageIndex, customerPage: null, selectedBlockId: null }),
  showCustomerPage: (customerPage) => set({ customerPage, selectedBlockId: null }),
  select: (selectedBlockId) => set({ selectedBlockId }),
  setDevice: (device) => set({ device }),
  setSaving: () => set({ saveState: "saving" }),

  saved: (version, savedRevision) =>
    set({ version, savedRevision, saveState: get().revision === savedRevision ? "saved" : "dirty", error: null }),

  saveFailed: (state, error, failedRevision) => set({ saveState: state, error, failedRevision }),

  loadDraft: (draft, resetHistory) =>
    set((state) => ({
      document: draft.document, version: draft.version, publishedVersion: draft.publishedVersion, publishedAt: draft.publishedAt,
      savedRevision: state.revision, saveState: "saved", error: null,
      ...(resetHistory ? { history: emptyHistory(), selectedBlockId: null, pageIndex: Math.min(state.pageIndex, draft.document.pages.length - 1) } : {}),
    })),
}));

export const canPublish = (role: StoreRole) => role === "OWNER" || role === "MANAGER";
