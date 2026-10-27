import type { LucideIcon } from "lucide-react";
import type { ComponentType } from "react";
import type { FacetValue, SearchHit } from "@/lib/search/types";
import type { Block, BlockType, BlogPostSummary, Props, PublicStore } from "@/lib/sites/types";

/** An editable property of a block; the editor builds its form from these. Mirrors site-service's FieldSpec. */
export type FieldDef =
  | { kind: "text"; name: string; label: string; max: number; required?: boolean; multiline?: boolean; markdown?: boolean; help?: string }
  | { kind: "link"; name: string; label: string; help?: string }
  | { kind: "image"; name: string; label: string; required?: boolean }
  | { kind: "choice"; name: string; label: string; options: { value: string; label: string }[] }
  | { kind: "number"; name: string; label: string; min: number; max: number; step?: number; suffix?: string }
  | { kind: "boolean"; name: string; label: string }
  | { kind: "items"; name: string; label: string; itemLabel: string; max: number; fields: FieldDef[] };

/** What a block can draw on besides its own props. The live site fills it on the server; the editor in the browser. */
export interface BlockContext {
  store: PublicStore;
  /** Prefix for links within the site: "" on the dealer's subdomain, "/s/{handle}" on the path fallback. */
  base: string;
  /** The page of the site that lists the full stock, for "see all" links. */
  stockPath: string;
  /** Ads for a stock block, already filtered and sorted for it. */
  adsFor: (block: Block) => SearchHit[];
  brands: FacetValue[];
  posts: BlogPostSummary[];
  /** The live page's query (stock filters); empty in the editor. */
  params: Record<string, string>;
  editing: boolean;
  /** The dealer shows prices (the "prices" switch). */
  showPrices: boolean;
}

export interface BlockRenderProps {
  block: Block;
  context: BlockContext;
  /** Position on the page; the first block may take the page's main heading. */
  index: number;
}

export interface BlockDefinition {
  type: BlockType;
  label: string;
  description: string;
  icon: LucideIcon;
  group: "Intro" | "Stock" | "Content" | "Contact";
  fields: FieldDef[];
  defaults: Props;
  /** Shows the store's ads (the renderer fetches them). */
  usesAds?: boolean;
  Render: ComponentType<BlockRenderProps>;
}

/** A link inside the site, prefixed for the path fallback; other links pass through unchanged. */
export function siteHref(base: string, link: string | undefined): string {
  if (!link) return base || "/";
  if (link.startsWith("/") && !link.startsWith("//")) return link === "/" ? base || "/" : `${base}${link}`;
  return link;
}

export const str = (props: Props, name: string, fallback = ""): string =>
  typeof props[name] === "string" ? (props[name] as string) : fallback;

export const num = (props: Props, name: string, fallback: number): number =>
  typeof props[name] === "number" ? (props[name] as number) : fallback;

export const bool = (props: Props, name: string, fallback: boolean): boolean =>
  typeof props[name] === "boolean" ? (props[name] as boolean) : fallback;

export const items = (props: Props, name: string): Props[] =>
  Array.isArray(props[name]) ? (props[name] as Props[]) : [];
