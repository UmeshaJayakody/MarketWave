import type { Block, Page, Props, SiteDocument, Theme } from "./types";

/**
 * Every change in the site editor is a Command that knows how to apply and undo itself, so
 * undo/redo is two stacks of commands (Command pattern). Commands never mutate: they return
 * a new document, which keeps React renders and autosave simple.
 */
export interface Command {
  label: string;
  apply(document: SiteDocument): SiteDocument;
  undo(document: SiteDocument): SiteDocument;
  /** Consecutive commands with the same key (typing in one field) merge into one undo step. */
  mergeKey?: string;
  merge?(next: Command): Command;
}

const withPage = (document: SiteDocument, pageIndex: number, change: (page: Page) => Page): SiteDocument => ({
  ...document,
  pages: document.pages.map((page, i) => (i === pageIndex ? change(page) : page)),
});

const withBlocks = (document: SiteDocument, pageIndex: number, change: (blocks: Block[]) => Block[]): SiteDocument =>
  withPage(document, pageIndex, (page) => ({ ...page, blocks: change(page.blocks) }));

export function addBlock(pageIndex: number, index: number, block: Block): Command {
  return {
    label: "Add block",
    apply: (doc) => withBlocks(doc, pageIndex, (blocks) => [...blocks.slice(0, index), block, ...blocks.slice(index)]),
    undo: (doc) => withBlocks(doc, pageIndex, (blocks) => blocks.filter((b) => b.id !== block.id)),
  };
}

export function removeBlock(document: SiteDocument, pageIndex: number, blockId: string): Command {
  const index = document.pages[pageIndex].blocks.findIndex((b) => b.id === blockId);
  const removed = document.pages[pageIndex].blocks[index];
  return {
    label: "Delete block",
    apply: (doc) => withBlocks(doc, pageIndex, (blocks) => blocks.filter((b) => b.id !== blockId)),
    undo: (doc) => withBlocks(doc, pageIndex, (blocks) => [...blocks.slice(0, index), removed, ...blocks.slice(index)]),
  };
}

export function moveBlock(pageIndex: number, from: number, to: number): Command {
  const move = (blocks: Block[], a: number, b: number) => {
    const next = [...blocks];
    const [moved] = next.splice(a, 1);
    next.splice(b, 0, moved);
    return next;
  };
  return {
    label: "Move block",
    apply: (doc) => withBlocks(doc, pageIndex, (blocks) => move(blocks, from, to)),
    undo: (doc) => withBlocks(doc, pageIndex, (blocks) => move(blocks, to, from)),
  };
}

/**
 * An edit that sets one value. Typing several characters in a row produces several of these
 * with the same key; they merge, so one undo reverts the whole burst.
 */
interface Mergeable<T> extends Command {
  after: T;
}

function mergeable<T>(label: string, key: string, before: T, after: T, set: (value: T) => (doc: SiteDocument) => SiteDocument): Mergeable<T> {
  return {
    label,
    mergeKey: key,
    after,
    apply: set(after),
    undo: set(before),
    merge: (next) => mergeable(label, key, before, (next as Mergeable<T>).after, set),
  };
}

export function updateBlockProps(pageIndex: number, blockId: string, before: Props, after: Props): Command {
  return mergeable("Edit block", `props:${blockId}`, before, after, (props) => (doc) =>
    withBlocks(doc, pageIndex, (blocks) => blocks.map((b) => (b.id === blockId ? { ...b, props } : b))));
}

export function setTheme(before: Theme, after: Theme): Command {
  return mergeable("Change theme", "theme", before, after, (theme) => (doc) => ({ ...doc, theme }));
}

export function setFooter(before: string, after: string): Command {
  return mergeable("Edit footer", "footer", before, after, (text) => (doc) => ({ ...doc, footer: { ...doc.footer, text } }));
}

/** The site's feature switches, its customers' pages, or its emails. */
export type SiteSection = "features" | "accounts" | "emails";

const SECTION_LABELS: Record<SiteSection, string> = {
  features: "Switch a feature", accounts: "Edit a customer page", emails: "Edit emails",
};

export function setSection<K extends SiteSection>(key: K, before: SiteDocument[K], after: SiteDocument[K]): Command {
  return mergeable(SECTION_LABELS[key], key, before, after, (value) => (doc) => ({ ...doc, [key]: value }));
}

export type PageSettings = Pick<Page, "title" | "slug" | "showInNav" | "seo">;

export function updatePage(pageIndex: number, before: PageSettings, after: PageSettings): Command {
  return mergeable("Edit page", `page:${pageIndex}`, before, after, (settings) => (doc) =>
    withPage(doc, pageIndex, (page) => ({ ...page, ...settings })));
}

export function addPage(page: Page): Command {
  return {
    label: "Add page",
    apply: (doc) => ({ ...doc, pages: [...doc.pages, page] }),
    undo: (doc) => ({ ...doc, pages: doc.pages.filter((p) => p !== page && p.slug !== page.slug) }),
  };
}

export function removePage(document: SiteDocument, pageIndex: number): Command {
  const removed = document.pages[pageIndex];
  return {
    label: "Delete page",
    apply: (doc) => ({ ...doc, pages: doc.pages.filter((_, i) => i !== pageIndex) }),
    undo: (doc) => ({ ...doc, pages: [...doc.pages.slice(0, pageIndex), removed, ...doc.pages.slice(pageIndex)] }),
  };
}

/** Applying a template replaces everything; undo brings the previous draft back. */
export function replaceDocument(before: SiteDocument, after: SiteDocument): Command {
  return { label: "Apply template", apply: () => after, undo: () => before };
}

const MERGE_WINDOW_MS = 1000;

/** Undo and redo stacks. Pure: each operation returns the next history and document. */
export interface History {
  past: Command[];
  future: Command[];
  lastAt: number;
}

export const emptyHistory = (): History => ({ past: [], future: [], lastAt: 0 });

export function execute(history: History, document: SiteDocument, command: Command, now = Date.now()): { history: History; document: SiteDocument } {
  const last = history.past.at(-1);
  const merges = last?.mergeKey && last.mergeKey === command.mergeKey && last.merge && now - history.lastAt < MERGE_WINDOW_MS;
  const past = merges ? [...history.past.slice(0, -1), last.merge!(command)] : [...history.past, command].slice(-100);
  return { history: { past, future: [], lastAt: now }, document: command.apply(document) };
}

export function undo(history: History, document: SiteDocument): { history: History; document: SiteDocument } | null {
  const command = history.past.at(-1);
  if (!command) return null;
  return { history: { past: history.past.slice(0, -1), future: [command, ...history.future], lastAt: 0 }, document: command.undo(document) };
}

export function redo(history: History, document: SiteDocument): { history: History; document: SiteDocument } | null {
  const [command, ...rest] = history.future;
  if (!command) return null;
  return { history: { past: [...history.past, command], future: rest, lastAt: 0 }, document: command.apply(document) };
}

/** A fresh, unique block id like "faq-k3x9a2". */
export function newBlockId(type: string): string {
  return `${type.toLowerCase().replaceAll("_", "-")}-${Math.random().toString(36).slice(2, 8)}`;
}
