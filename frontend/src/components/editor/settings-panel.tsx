"use client";

import { Trash2Icon, XIcon } from "lucide-react";
import { BLOCKS } from "@/blocks/registry";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Textarea } from "@/components/ui/textarea";
import { removeBlock, removePage, setFooter, setTheme, updateBlockProps, updatePage } from "@/lib/sites/commands";
import type { Theme, ThemeFont, ThemeRadius } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { useEditor } from "./editor-store";
import { PropsForm } from "./field-input";
import { slugFor } from "./outline-panel";

/** Right side of the editor: the selected block's properties, or the site and page settings. */
export function SettingsPanel() {
  const selected = useEditor((state) => state.selectedBlockId);
  return selected ? <BlockProperties blockId={selected} /> : <SiteSettings />;
}

function BlockProperties({ blockId }: { blockId: string }) {
  const document = useEditor((state) => state.document)!;
  const pageIndex = useEditor((state) => state.pageIndex);
  const { run, select } = useEditor.getState();
  const block = document.pages[pageIndex].blocks.find((b) => b.id === blockId);
  if (!block) return <SiteSettings />;
  const definition = BLOCKS[block.type];
  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 font-semibold"><definition.icon className="size-4 text-primary" /> {definition.label}</h2>
        <Button variant="ghost" size="icon" className="size-8" aria-label="Close properties" onClick={() => select(null)}><XIcon /></Button>
      </div>
      <PropsForm fields={definition.fields} props={block.props}
        onChange={(props) => run(updateBlockProps(pageIndex, block.id, block.props, props))} />
      <Button variant="ghost" size="sm" className="text-destructive" onClick={() => { run(removeBlock(document, pageIndex, block.id)); select(null); }}>
        <Trash2Icon /> Delete block
      </Button>
    </div>
  );
}

const FONTS: { value: ThemeFont; label: string }[] = [
  { value: "inter", label: "Inter (clean)" },
  { value: "poppins", label: "Poppins (friendly)" },
  { value: "montserrat", label: "Montserrat (bold)" },
  { value: "playfair", label: "Playfair (elegant)" },
];
const RADII: { value: ThemeRadius; label: string }[] = [
  { value: "none", label: "Square" }, { value: "sm", label: "Slight" }, { value: "md", label: "Rounded" },
  { value: "lg", label: "Round" }, { value: "full", label: "Pill" },
];

function SiteSettings() {
  const document = useEditor((state) => state.document)!;
  const pageIndex = useEditor((state) => state.pageIndex);
  const { run, setPage } = useEditor.getState();
  const theme = document.theme;
  const page = document.pages[pageIndex];
  const changeTheme = (change: Partial<Theme>) => run(setTheme(theme, { ...theme, ...change }));
  const settings = { title: page.title, slug: page.slug, showInNav: page.showInNav, seo: page.seo };
  const changePage = (change: Partial<typeof settings>) => run(updatePage(pageIndex, settings, { ...settings, ...change }));

  return (
    <div className="flex flex-col gap-8">
      <section className="flex flex-col gap-4" aria-labelledby="theme-heading">
        <h2 id="theme-heading" className="font-semibold">Theme</h2>
        <div className="grid grid-cols-2 gap-3">
          <ColorInput label="Main colour" value={theme.primary} onChange={(primary) => changeTheme({ primary })} />
          <ColorInput label="Accent colour" value={theme.accent} onChange={(accent) => changeTheme({ accent })} />
        </div>
        <fieldset className="flex flex-col gap-1.5">
          <legend className="caps mb-2 text-muted-foreground">Background</legend>
          <div className="flex rounded-md border p-0.5">
            {(["light", "dark"] as const).map((mode) => (
              <button key={mode} type="button" aria-pressed={theme.mode === mode} onClick={() => changeTheme({ mode })}
                className={cn("flex-1 rounded px-2 py-1 text-sm capitalize", theme.mode === mode ? "bg-primary text-primary-foreground" : "hover:bg-muted")}>
                {mode}
              </button>
            ))}
          </div>
        </fieldset>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="theme-font">Font</Label>
          <NativeSelect id="theme-font" value={theme.font} onChange={(event) => changeTheme({ font: event.target.value as ThemeFont })}>
            {FONTS.map((font) => <option key={font.value} value={font.value}>{font.label}</option>)}
          </NativeSelect>
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="theme-radius">Corners</Label>
          <NativeSelect id="theme-radius" value={theme.radius} onChange={(event) => changeTheme({ radius: event.target.value as ThemeRadius })}>
            {RADII.map((radius) => <option key={radius.value} value={radius.value}>{radius.label}</option>)}
          </NativeSelect>
        </div>
      </section>

      <section className="flex flex-col gap-4" aria-labelledby="page-heading">
        <h2 id="page-heading" className="font-semibold">Page: {page.title}</h2>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="page-title">Name in the menu</Label>
          <Input id="page-title" maxLength={60} value={page.title} onChange={(event) => changePage({ title: event.target.value })} />
        </div>
        {pageIndex > 0 && (
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="page-slug">Address</Label>
            <div className="flex items-center gap-1 text-sm text-muted-foreground">
              /<Input id="page-slug" maxLength={40} value={page.slug}
                onChange={(event) => changePage({ slug: event.target.value.toLowerCase().replace(/[^a-z0-9-]/g, "-") })}
                onBlur={() => changePage({ slug: slugFor(page.slug, document.pages.filter((_, i) => i !== pageIndex).map((p) => p.slug)) })} />
            </div>
          </div>
        )}
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={page.showInNav} onChange={(event) => changePage({ showInNav: event.target.checked })} />
          Show in the menu
        </label>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="seo-title">Search engine title</Label>
          <Input id="seo-title" maxLength={70} value={page.seo.title ?? ""} placeholder={page.title}
            onChange={(event) => changePage({ seo: { ...page.seo, title: event.target.value } })} />
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="seo-description">Search engine description</Label>
          <Textarea id="seo-description" rows={3} maxLength={160} value={page.seo.description ?? ""}
            onChange={(event) => changePage({ seo: { ...page.seo, description: event.target.value } })} />
        </div>
        {pageIndex > 0 && (
          <Button variant="ghost" size="sm" className="self-start text-destructive"
            onClick={() => { run(removePage(document, pageIndex)); setPage(0); }}>
            <Trash2Icon /> Delete this page
          </Button>
        )}
      </section>

      <section className="flex flex-col gap-1.5" aria-labelledby="footer-heading">
        <h2 id="footer-heading" className="font-semibold">Footer</h2>
        <Label htmlFor="footer-text" className="sr-only">Footer text</Label>
        <Textarea id="footer-text" rows={2} maxLength={300} value={document.footer.text ?? ""}
          onChange={(event) => run(setFooter(document.footer.text ?? "", event.target.value))} />
      </section>
    </div>
  );
}

function ColorInput({ label, value, onChange }: { label: string; value: string; onChange: (value: string) => void }) {
  return (
    <label className="flex flex-col gap-1.5 text-sm font-medium">
      {label}
      <span className="flex items-center gap-2 rounded-md border p-1.5">
        <input type="color" value={value} onChange={(event) => onChange(event.target.value)} className="size-8 cursor-pointer rounded border-0 bg-transparent" />
        <span className="font-mono text-xs">{value}</span>
      </span>
    </label>
  );
}
