"use client";

import { useQuery } from "@tanstack/react-query";
import { useParams } from "next/navigation";
import { useEffect } from "react";
import { Alert } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { siteApi, storesApi } from "@/lib/sites/api";
import { useEditor } from "./editor-store";
import { EditorToolbar } from "./editor-toolbar";
import { OutlinePanel } from "./outline-panel";
import { PreviewPane } from "./preview-pane";
import { SettingsPanel } from "./settings-panel";
import { useAutosave } from "./use-autosave";

/**
 * The page builder: pages and blocks on the left, the live preview in the middle, the
 * selected block's (or the site's) settings on the right. Every change is an undoable
 * command; the draft autosaves and goes live only when published.
 */
export function SiteEditor() {
  const { storeId } = useParams<{ storeId: string }>();
  const draft = useQuery({ queryKey: ["editor", "draft", storeId], queryFn: () => siteApi.draft(storeId), staleTime: Infinity, refetchOnWindowFocus: false });
  const details = useQuery({ queryKey: ["stores", storeId], queryFn: () => storesApi.details(storeId) });
  const ready = useEditor((state) => state.document !== null && state.storeId === storeId);

  useEffect(() => {
    if (draft.data && details.data) useEditor.getState().init(draft.data, details.data.store, details.data.role);
  }, [draft.data, details.data]);

  useEffect(() => {
    const shortcuts = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement;
      // Inside a text field, Ctrl+Z is the field's own undo.
      if (target.closest("input, textarea, select, [contenteditable]")) return;
      if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== "z" && event.key.toLowerCase() !== "y") return;
      event.preventDefault();
      if (event.key.toLowerCase() === "y" || event.shiftKey) useEditor.getState().redo();
      else useEditor.getState().undo();
    };
    window.addEventListener("keydown", shortcuts);
    return () => window.removeEventListener("keydown", shortcuts);
  }, []);

  useAutosave();

  if (draft.isError || details.isError) {
    return <div className="p-8"><Alert variant="error">{errorMessage(draft.error ?? details.error)}</Alert></div>;
  }
  if (!ready) return <Skeleton className="m-4 h-[80vh]" />;

  return (
    <div className="grid h-dvh grid-rows-[auto_1fr]">
      <EditorToolbar />
      <div className="grid min-h-0 grid-cols-1 lg:grid-cols-[260px_minmax(0,1fr)_320px]">
        <aside aria-label="Pages and blocks" className="hidden overflow-y-auto border-r bg-card p-4 lg:block"><OutlinePanel /></aside>
        <main className="flex min-h-0 flex-col">
          <p className="border-b bg-warning/20 px-4 py-2 text-sm lg:hidden">The editor needs a larger screen. Here you can preview your site.</p>
          <div className="min-h-0 flex-1"><PreviewPane /></div>
        </main>
        <aside aria-label="Settings" className="hidden overflow-y-auto border-l bg-card p-4 lg:block"><SettingsPanel /></aside>
      </div>
    </div>
  );
}
