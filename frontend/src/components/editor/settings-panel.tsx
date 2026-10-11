"use client";

import { Trash2Icon, XIcon } from "lucide-react";
import { BLOCKS } from "@/blocks/registry";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Textarea } from "@/components/ui/textarea";
import type { FieldDef } from "@/blocks/types";
import { removeBlock, removePage, setFooter, setSection, setTheme, updateBlockProps, updatePage } from "@/lib/sites/commands";
import { featureOn } from "@/lib/sites/customer-paths";
import type { Props, SiteFeature, Theme, ThemeFont, ThemeRadius } from "@/lib/sites/types";
import { useEditor, type CustomerPage } from "./editor-store";
import { PropsForm } from "./field-input";
import { slugFor } from "./outline-panel";

/** Right side of the editor: the selected block's properties, or the site and page settings. */
export function SettingsPanel() {
  const selected = useEditor((state) => state.selectedBlockId);
  const customerPage = useEditor((state) => state.customerPage);
  if (customerPage) return <CustomerPageSettings page={customerPage} />;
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
  { value: "hanken", label: "Hanken Grotesk (MarketWave)" },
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
  const storeName = useEditor((state) => state.store?.name ?? "your store");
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
        <div className="flex flex-col gap-1.5">
          <p className="caps text-muted-foreground">Background</p>
          <SegmentedControl label="Background" value={theme.mode} onValueChange={(mode) => changeTheme({ mode })}
            className="w-full *:flex-1" segments={[{ value: "light", label: "Light" }, { value: "dark", label: "Dark" }]} />
        </div>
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

      <FeatureSwitches />

      <section className="flex flex-col gap-1.5" aria-labelledby="emails-heading">
        <h2 id="emails-heading" className="font-semibold">Emails to your customers</h2>
        <p className="text-sm text-muted-foreground">They come in your name, with your logo and colour. Close them with:</p>
        <Label htmlFor="emails-sign-off" className="sr-only">Sign-off</Label>
        <Textarea id="emails-sign-off" rows={2} maxLength={200} placeholder={`The team at ${storeName}`}
          value={document.emails?.signOff ?? ""}
          onChange={(event) => run(setSection("emails", document.emails, { ...document.emails, signOff: event.target.value || undefined }))} />
      </section>
    </div>
  );
}

const FEATURES: { feature: SiteFeature; label: string; description: string }[] = [
  { feature: "accounts", label: "Customer accounts", description: "Visitors sign up and sign in on your site" },
  { feature: "preorders", label: "Pre-orders", description: "Customers register for vehicles on their way" },
  { feature: "chat", label: "Messages", description: "Customers message you about a vehicle; you reply from MarketWave" },
  { feature: "saved", label: "Saved vehicles", description: "Customers keep a list of vehicles they like" },
  { feature: "notifications", label: "Notifications", description: "A bell on your site for pre-order news and replies" },
  { feature: "prices", label: "Prices", description: "Show prices on your vehicles" },
  { feature: "phone", label: "Phone", description: "Show your phone number and a call button" },
  { feature: "whatsapp", label: "WhatsApp", description: "A WhatsApp button on each vehicle" },
];

/** What visitors and customers can do on the site; everything is on until switched off. */
function FeatureSwitches() {
  const document = useEditor((state) => state.document)!;
  const { run } = useEditor.getState();
  const accounts = featureOn(document, "accounts");
  return (
    <section className="flex flex-col gap-3" aria-labelledby="features-heading">
      <h2 id="features-heading" className="font-semibold">Website features</h2>
      <ul className="flex flex-col divide-y border-y">
        {FEATURES.map(({ feature, label, description }) => {
          // Pre-orders, messages, saved vehicles and the bell all need customer accounts.
          const needsAccounts = ["preorders", "chat", "saved", "notifications"].includes(feature);
          return (
            <li key={feature}>
              <label className="flex items-start gap-3 py-2.5 text-sm">
                <input type="checkbox" className="mt-0.5 size-4 accent-primary" checked={featureOn(document, feature)}
                  disabled={needsAccounts && !accounts}
                  onChange={(event) => run(setSection("features", document.features,
                    { ...document.features, [feature]: event.target.checked }))} />
                <span className="flex flex-col">
                  <span className="font-medium">{label}</span>
                  <span className="text-xs text-muted-foreground">
                    {needsAccounts && !accounts ? "Needs customer accounts" : description}
                  </span>
                </span>
              </label>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

const CUSTOMER_PAGE_FIELDS: Record<CustomerPage, { title: string; description: string; fields: FieldDef[] }> = {
  signIn: {
    title: "Sign-in page", description: "Beside the sign-in form, and on the password recovery pages.",
    fields: [
      { kind: "image", name: "image", label: "Photo" },
      { kind: "text", name: "headline", label: "Headline", max: 80, help: "Welcome back" },
      { kind: "text", name: "text", label: "Words under it", max: 300, multiline: true },
    ],
  },
  signUp: {
    title: "Sign-up page", description: "Beside the form for a new account, and the email confirmation.",
    fields: [
      { kind: "image", name: "image", label: "Photo" },
      { kind: "text", name: "headline", label: "Headline", max: 80 },
      { kind: "text", name: "text", label: "Words under it", max: 300, multiline: true },
    ],
  },
  area: {
    title: "Account pages", description: "The top of every page in your customers' accounts.",
    fields: [
      { kind: "text", name: "welcome", label: "Welcome", max: 80, help: "My account" },
      { kind: "text", name: "text", label: "Words under it", max: 300, multiline: true },
      { kind: "image", name: "image", label: "Banner photo" },
    ],
  },
};

/** The words and photo of one of the customer's pages; without a photo, the store's cover is used. */
function CustomerPageSettings({ page }: { page: CustomerPage }) {
  const document = useEditor((state) => state.document)!;
  const { run, setPage } = useEditor.getState();
  const { title, description, fields } = CUSTOMER_PAGE_FIELDS[page];
  const accounts = document.accounts ?? {};
  const props = (accounts[page] ?? {}) as Props;
  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-between gap-2">
        <h2 className="font-semibold">{title}</h2>
        <Button variant="ghost" size="icon" className="size-8" aria-label="Back to the site's pages" onClick={() => setPage(0)}><XIcon /></Button>
      </div>
      <p className="text-sm text-muted-foreground">{description}</p>
      <PropsForm fields={fields} props={props}
        onChange={(next) => run(setSection("accounts", document.accounts, { ...accounts, [page]: next }))} />
    </div>
  );
}

function ColorInput({ label, value, onChange }: { label: string; value: string; onChange: (value: string) => void }) {
  return (
    <label className="flex flex-col gap-1.5 text-sm font-medium">
      {label}
      <span className="flex items-center gap-2 border p-1.5">
        <input type="color" value={value} onChange={(event) => onChange(event.target.value)} className="size-8 cursor-pointer border-0 bg-transparent" />
        <span className="font-mono text-xs">{value}</span>
      </span>
    </label>
  );
}
