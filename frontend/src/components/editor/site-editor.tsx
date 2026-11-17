"use client";

import { useQuery } from "@tanstack/react-query";
import { PanelLeftIcon, SlidersHorizontalIcon } from "lucide-react";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { QueryError } from "@/components/ui/query-state";
import { Sheet, SheetContent, SheetDescription, SheetTitle } from "@/components/ui/sheet";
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
    return (
      <div className="mx-auto max-w-2xl p-8">
        <QueryError error={draft.error ?? details.error} retrying={draft.isFetching || details.isFetching}
          retry={() => {
            if (draft.isError) void draft.refetch();
            if (details.isError) void details.refetch();
          }} />
      </div>
    );
  }
  if (!ready) return <LogoLoader className="m-4 h-[80vh]" />;

  return (
    <div className="grid h-dvh grid-rows-[auto_1fr]">
      <EditorToolbar />
      <div className="grid min-h-0 grid-cols-1 lg:grid-cols-[260px_minmax(0,1fr)_320px]">
        <aside aria-label="Pages and blocks" className="hidden overflow-y-auto border-r bg-card p-4 lg:block"><OutlinePanel /></aside>
        <main className="flex min-h-0 flex-col">
          <p className="border-b bg-warning/15 px-4 py-2 text-sm md:hidden">The editor needs a larger screen. Here you can preview your site.</p>
          <TabletPanels />
          <div className="min-h-0 flex-1"><PreviewPane /></div>
        </main>
        <aside aria-label="Settings" className="hidden overflow-y-auto border-l bg-card p-4 lg:block"><SettingsPanel /></aside>
      </div>
    </div>
  );
}

/** Tablets (md up to lg) have room for the preview only: the two panels slide in over it. */
const TABLET = "(min-width: 48rem) and (max-width: 63.98rem)";

function TabletPanels() {
  const [panel, setPanel] = useState<"outline" | "settings" | null>(null);

  useEffect(() => {
    const tablet = window.matchMedia(TABLET);
    // Wider than a tablet, the panels are on the page: no sheet stays open over them.
    const closeWhenWide = () => !tablet.matches && setPanel(null);
    tablet.addEventListener("change", closeWhenWide);
    // Choosing a block, in the preview or the outline, opens its settings.
    const unsubscribe = useEditor.subscribe((state, previous) => {
      if (tablet.matches && state.selectedBlockId && state.selectedBlockId !== previous.selectedBlockId) setPanel("settings");
    });
    return () => {
      tablet.removeEventListener("change", closeWhenWide);
      unsubscribe();
    };
  }, []);

  const sheet = (which: "outline" | "settings") => ({
    open: panel === which,
    onOpenChange: (open: boolean) => setPanel(open ? which : null),
  });

  return (
    <div className="hidden items-center gap-2 border-b bg-card px-3 py-2 md:flex lg:hidden">
      <Button variant="outline" size="sm" onClick={() => setPanel("outline")}><PanelLeftIcon /> Pages and blocks</Button>
      <Button variant="outline" size="sm" onClick={() => setPanel("settings")} className="ml-auto"><SlidersHorizontalIcon /> Settings</Button>
      <Sheet {...sheet("outline")}>
        <SheetContent side="left" className="w-[320px] overflow-y-auto">
          <SheetTitle className="caps text-muted-foreground">Pages and blocks</SheetTitle>
          <SheetDescription className="sr-only">Choose a page, add blocks and drag them into order.</SheetDescription>
          <OutlinePanel />
        </SheetContent>
      </Sheet>
      <Sheet {...sheet("settings")}>
        <SheetContent className="w-[360px] overflow-y-auto">
          <SheetTitle className="caps text-muted-foreground">Settings</SheetTitle>
          <SheetDescription className="sr-only">The selected block, or the site and this page when no block is selected.</SheetDescription>
          <SettingsPanel />
        </SheetContent>
      </Sheet>
    </div>
  );
}
