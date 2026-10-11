"use client";

import { closestCenter, DndContext, KeyboardSensor, PointerSensor, useSensor, useSensors, type DragEndEvent } from "@dnd-kit/core";
import { SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from "@dnd-kit/sortable";
import { CSS } from "@dnd-kit/utilities";
import { CopyIcon, FileTextIcon, GripVerticalIcon, PlusIcon, Trash2Icon, UserRoundIcon } from "lucide-react";
import { useId, useState } from "react";
import { BLOCKS, BLOCK_GROUPS } from "@/blocks/registry";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { addBlock, addPage, moveBlock, newBlockId, removeBlock } from "@/lib/sites/commands";
import type { Block, BlockType } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { featureOn } from "@/lib/sites/customer-paths";
import { useEditor, type CustomerPage } from "./editor-store";

// The site renderer's own paths, and the customer's pages (site-service refuses them as slugs too).
const RESERVED = new Set(["vehicles", "blog", "api", "sitemap.xml", "robots.txt", "login", "register", "forgot-password",
  "reset-password", "verify-email", "account"]);

const CUSTOMER_PAGES: { page: CustomerPage; title: string; path: string }[] = [
  { page: "signIn", title: "Sign in", path: "/login" },
  { page: "signUp", title: "Create account", path: "/register" },
  { page: "area", title: "Account", path: "/account" },
];

export function slugFor(title: string, taken: string[]): string {
  const base = title.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 36) || "page";
  let slug = RESERVED.has(base) ? `${base}-page` : base;
  for (let n = 2; taken.includes(slug); n++) slug = `${base}-${n}`;
  return slug;
}

/** Left side of the editor: the site's pages, and the blocks of the current page in order. */
export function OutlinePanel() {
  const document = useEditor((state) => state.document)!;
  const pageIndex = useEditor((state) => state.pageIndex);
  const customerPage = useEditor((state) => state.customerPage);
  const selected = useEditor((state) => state.selectedBlockId);
  const { run, setPage, select, showCustomerPage } = useEditor.getState();
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [newPage, setNewPage] = useState<string | null>(null);
  const dndId = useId();
  const page = document.pages[pageIndex];
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  );

  const onDragEnd = ({ active, over }: DragEndEvent) => {
    if (!over || active.id === over.id) return;
    const from = page.blocks.findIndex((b) => b.id === active.id);
    const to = page.blocks.findIndex((b) => b.id === over.id);
    run(moveBlock(pageIndex, from, to));
  };

  const insert = (type: BlockType) => {
    const block: Block = { id: newBlockId(type), type, props: structuredClone(BLOCKS[type].defaults) };
    const after = page.blocks.findIndex((b) => b.id === selected);
    run(addBlock(pageIndex, after >= 0 ? after + 1 : page.blocks.length, block));
    select(block.id);
    setPaletteOpen(false);
  };

  const duplicate = (block: Block) => {
    const copy = { ...structuredClone(block), id: newBlockId(block.type) };
    run(addBlock(pageIndex, page.blocks.indexOf(block) + 1, copy));
    select(copy.id);
  };

  const createPage = () => {
    const title = (newPage ?? "").trim();
    if (!title) return;
    const slug = slugFor(title, document.pages.map((p) => p.slug));
    run(addPage({ slug, title, showInNav: true, seo: {}, blocks: [{ id: newBlockId("RICH_TEXT"), type: "RICH_TEXT", props: { heading: title, body: "" } }] }));
    setPage(document.pages.length);
    setNewPage(null);
  };

  return (
    <div className="flex flex-col gap-6">
      <section aria-labelledby="pages-heading" className="flex flex-col gap-2">
        <h2 id="pages-heading" className="text-xs font-semibold tracking-wide text-muted-foreground uppercase">Pages</h2>
        <ul className="flex flex-col gap-0.5">
          {document.pages.map((p, i) => (
            <li key={p.slug || "home"}>
              <button type="button" onClick={() => setPage(i)} aria-current={!customerPage && i === pageIndex ? "page" : undefined}
                className={cn("flex w-full items-center gap-2 px-2 py-1.5 text-left text-sm",
                  !customerPage && i === pageIndex ? "bg-primary/10 font-medium text-primary" : "hover:bg-muted")}>
                <FileTextIcon className="size-4 shrink-0" />
                <span className="truncate">{p.title || "Untitled"}</span>
                <span className="ml-auto truncate text-xs text-muted-foreground">/{p.slug}</span>
              </button>
            </li>
          ))}
        </ul>
        {newPage === null ? (
          <Button variant="ghost" size="sm" className="justify-start" disabled={document.pages.length >= 12} onClick={() => setNewPage("")}>
            <PlusIcon /> Add page
          </Button>
        ) : (
          <form className="flex gap-1" onSubmit={(event) => { event.preventDefault(); createPage(); }}>
            <Input autoFocus aria-label="New page name" placeholder="e.g. Services" value={newPage} maxLength={60}
              onChange={(event) => setNewPage(event.target.value)} onKeyDown={(event) => event.key === "Escape" && setNewPage(null)} className="h-8" />
            <Button type="submit" size="sm">Add</Button>
          </form>
        )}
      </section>

      <section aria-labelledby="customer-pages-heading" className="flex flex-col gap-2">
        <h2 id="customer-pages-heading" className="text-xs font-semibold tracking-wide text-muted-foreground uppercase">Customer pages</h2>
        {featureOn(document, "accounts") ? (
          <ul className="flex flex-col gap-0.5">
            {CUSTOMER_PAGES.map(({ page: which, title, path }) => (
              <li key={which}>
                <button type="button" onClick={() => showCustomerPage(which)} aria-current={customerPage === which ? "page" : undefined}
                  className={cn("flex w-full items-center gap-2 px-2 py-1.5 text-left text-sm",
                    customerPage === which ? "bg-primary/10 font-medium text-primary" : "hover:bg-muted")}>
                  <UserRoundIcon className="size-4 shrink-0" />
                  <span className="truncate">{title}</span>
                  <span className="ml-auto truncate text-xs text-muted-foreground">{path}</span>
                </button>
              </li>
            ))}
          </ul>
        ) : (
          <p className="text-sm text-muted-foreground">Customer accounts are switched off in the site settings.</p>
        )}
      </section>

      {!customerPage && (
        <section aria-labelledby="blocks-heading" className="flex flex-col gap-2">
          <h2 id="blocks-heading" className="text-xs font-semibold tracking-wide text-muted-foreground uppercase">Blocks on “{page.title}”</h2>
          <DndContext id={dndId} sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
            <SortableContext items={page.blocks.map((b) => b.id)} strategy={verticalListSortingStrategy}>
              <ul className="flex flex-col gap-1" aria-label="Blocks">
                {page.blocks.map((block) => (
                  <OutlineRow key={block.id} block={block} selected={block.id === selected} onSelect={() => select(block.id)}
                    onDuplicate={() => duplicate(block)} onDelete={() => { run(removeBlock(document, pageIndex, block.id)); select(null); }} />
                ))}
              </ul>
            </SortableContext>
          </DndContext>
          {page.blocks.length === 0 && <p className="text-sm text-muted-foreground">This page is empty.</p>}
          <Button variant="outline" size="sm" onClick={() => setPaletteOpen(true)} disabled={page.blocks.length >= 40}>
            <PlusIcon /> Add block
          </Button>
        </section>
      )}

      <Dialog open={paletteOpen} onOpenChange={setPaletteOpen}>
        <DialogContent className="max-w-2xl">
          <DialogTitle>Add a block</DialogTitle>
          <DialogDescription>It goes {selected ? "after the selected block" : "at the end of the page"}.</DialogDescription>
          {BLOCK_GROUPS.map((group) => (
            <div key={group} className="flex flex-col gap-2">
              <h3 className="text-sm font-semibold">{group}</h3>
              <ul className="grid gap-2 sm:grid-cols-2">
                {Object.values(BLOCKS).filter((d) => d.group === group).map(({ type, label, description, icon: Icon }) => (
                  <li key={type}>
                    <button type="button" onClick={() => insert(type)}
                      className="flex w-full items-start gap-3 border p-3 text-left transition-colors hover:border-foreground/40 hover:bg-subtle">
                      <Icon className="mt-0.5 size-5 shrink-0 text-primary" />
                      <span className="flex flex-col">
                        <span className="text-sm font-medium">{label}</span>
                        <span className="text-xs text-muted-foreground">{description}</span>
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </DialogContent>
      </Dialog>
    </div>
  );
}

function OutlineRow({ block, selected, onSelect, onDuplicate, onDelete }: {
  block: Block; selected: boolean; onSelect: () => void; onDuplicate: () => void; onDelete: () => void;
}) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } = useSortable({ id: block.id });
  const definition = BLOCKS[block.type];
  const Icon = definition.icon;
  const heading = typeof block.props.heading === "string" ? block.props.heading : "";
  return (
    <li ref={setNodeRef} style={{ transform: CSS.Transform.toString(transform), transition }}
      className={cn("group flex items-center gap-1 border bg-card pr-1", selected && "border-primary ring-1 ring-primary", isDragging && "z-10 shadow-overlay")}>
      <button ref={setActivatorNodeRef} type="button" {...attributes} {...listeners} aria-label={`Drag ${definition.label} to reorder`}
        className="cursor-grab px-1 py-2 text-muted-foreground active:cursor-grabbing">
        <GripVerticalIcon className="size-4" />
      </button>
      <button type="button" onClick={onSelect} aria-pressed={selected} className="flex min-w-0 flex-1 items-center gap-2 py-2 text-left text-sm">
        <Icon className="size-4 shrink-0 text-primary" />
        <span className="flex min-w-0 flex-col">
          <span className="truncate font-medium">{definition.label}</span>
          {heading && <span className="truncate text-xs text-muted-foreground">{heading}</span>}
        </span>
      </button>
      <button type="button" onClick={onDuplicate} aria-label={`Duplicate ${definition.label}`} title="Duplicate"
        className="p-1 text-muted-foreground opacity-0 group-hover:opacity-100 hover:bg-muted focus-visible:opacity-100"><CopyIcon className="size-3.5" /></button>
      <button type="button" onClick={onDelete} aria-label={`Delete ${definition.label}`} title="Delete"
        className="p-1 text-muted-foreground opacity-0 group-hover:opacity-100 hover:bg-destructive/10 hover:text-destructive focus-visible:opacity-100"><Trash2Icon className="size-3.5" /></button>
    </li>
  );
}
