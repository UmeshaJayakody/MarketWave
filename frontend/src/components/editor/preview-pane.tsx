"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowDownIcon, ArrowUpIcon, Trash2Icon } from "lucide-react";
import type { MouseEvent } from "react";
import { PageBlocks, SiteShell, stockPathOf } from "@/blocks/site-renderer";
import type { BlockContext } from "@/blocks/types";
import { api } from "@/lib/api/client";
import { moveBlock, removeBlock } from "@/lib/sites/commands";
import { searchApi } from "@/lib/search/api";
import type { SearchHit } from "@/lib/search/types";
import { featureOn } from "@/lib/sites/customer-paths";
import type { Block, BlogPostSummary } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { CustomerPagePreview } from "./customer-page-preview";
import { useEditor, type Device } from "./editor-store";

const WIDTHS: Record<Device, string> = { desktop: "100%", tablet: "768px", mobile: "390px" };

const SORTERS: Record<string, (a: SearchHit, b: SearchHit) => number> = {
  newest: (a, b) => (b.publishedAt ?? "").localeCompare(a.publishedAt ?? ""),
  "price-low": (a, b) => a.price - b.price,
  "price-high": (a, b) => b.price - a.price,
  "year-newest": (a, b) => b.manufactureYear - a.manufactureYear,
};

/** The store's live ads, makes and posts, so stock and blog blocks preview with real content. */
function useStoreContent(storeId: string, handle: string) {
  const ads = useQuery({ queryKey: ["editor", "ads", storeId], queryFn: () => searchApi.search({ storeId, sort: "newest" }, null, 48), staleTime: 60_000 });
  const facets = useQuery({ queryKey: ["editor", "facets", storeId], queryFn: () => searchApi.facets({ storeId }), staleTime: 60_000 });
  const posts = useQuery({
    queryKey: ["editor", "posts", handle],
    queryFn: () => api<BlogPostSummary[]>(`/api/v1/sites/${handle}/posts?limit=12`, { auth: false }),
    staleTime: 60_000,
  });
  return { ads: ads.data?.items ?? [], brands: facets.data?.brand ?? [], posts: posts.data ?? [] };
}

/**
 * The page as visitors will see it, rendered by the same block components as the live site,
 * at the chosen device width (blocks respond to their container, not the window). Click a
 * block to edit it; links do not navigate while editing.
 */
export function PreviewPane() {
  const document = useEditor((state) => state.document)!;
  const store = useEditor((state) => state.store)!;
  const storeId = useEditor((state) => state.storeId);
  const handle = useEditor((state) => state.handle);
  const pageIndex = useEditor((state) => state.pageIndex);
  const customerPage = useEditor((state) => state.customerPage);
  const selected = useEditor((state) => state.selectedBlockId);
  const device = useEditor((state) => state.device);
  const { select, run } = useEditor.getState();
  const content = useStoreContent(storeId, handle);
  const page = document.pages[pageIndex];

  const context: BlockContext = {
    store,
    base: "",
    stockPath: stockPathOf(document),
    adsFor: (block) => {
      const sort = typeof block.props.sort === "string" ? block.props.sort : "newest";
      const limit = typeof block.props.limit === "number" ? block.props.limit : 12;
      return [...content.ads].sort(SORTERS[sort] ?? SORTERS.newest).slice(0, limit);
    },
    brands: content.brands,
    posts: content.posts,
    params: {},
    editing: true,
    showPrices: featureOn(document, "prices"),
  };

  const blockActions = (block: Block, index: number) => (
    <div className="absolute top-2 right-2 z-20 flex gap-0.5 border bg-background p-0.5 text-foreground shadow-overlay">
      <ToolButton label="Move up" disabled={index === 0} onClick={() => run(moveBlock(pageIndex, index, index - 1))}><ArrowUpIcon /></ToolButton>
      <ToolButton label="Move down" disabled={index === page.blocks.length - 1} onClick={() => run(moveBlock(pageIndex, index, index + 1))}><ArrowDownIcon /></ToolButton>
      <ToolButton label="Delete block" onClick={() => { run(removeBlock(document, pageIndex, block.id)); select(null); }}><Trash2Icon /></ToolButton>
    </div>
  );

  return (
    <div
      className="flex h-full justify-center overflow-auto bg-subtle p-4"
      // In the editor, links are for show: clicking selects the block instead.
      onClickCapture={(event: MouseEvent) => {
        if ((event.target as HTMLElement).closest("a")) event.preventDefault();
      }}
    >
      <div className="h-fit min-h-full overflow-hidden border bg-background transition-[width]" style={{ width: WIDTHS[device], maxWidth: "100%" }}>
        <SiteShell document={document} store={store} base="" currentSlug={customerPage ? undefined : page.slug} account="preview">
          {customerPage ? (
            <CustomerPagePreview page={customerPage} />
          ) : page.blocks.length === 0 ? (
            <p className="p-16 text-center text-muted-foreground">Add a block from the left to start this page.</p>
          ) : (
            <PageBlocks page={page} context={context} wrap={(block, element, index) => (
              <div
                key={block.id}
                role="button"
                tabIndex={0}
                aria-label={`Edit ${block.type.toLowerCase().replace("_", " ")} block`}
                aria-pressed={block.id === selected}
                onClick={() => select(block.id)}
                onKeyDown={(event) => event.key === "Enter" && event.target === event.currentTarget && select(block.id)}
                className={cn(
                  "relative cursor-pointer outline-offset-[-2px] focus-visible:outline-2 focus-visible:outline-primary",
                  block.id === selected ? "outline-2 outline-primary outline-solid" : "hover:outline-2 hover:outline-primary/40 hover:outline-dashed",
                )}
              >
                {element}
                {block.id === selected && blockActions(block, index)}
              </div>
            )} />
          )}
        </SiteShell>
      </div>
    </div>
  );
}

function ToolButton({ label, disabled, onClick, children }: { label: string; disabled?: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button type="button" aria-label={label} title={label} disabled={disabled}
      onClick={(event) => { event.stopPropagation(); onClick(); }}
      className="p-1.5 hover:bg-muted disabled:opacity-30 [&_svg]:size-4">
      {children}
    </button>
  );
}
