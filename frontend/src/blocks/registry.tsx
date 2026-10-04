import {
  BarChart3Icon, BookOpenIcon, CalculatorIcon, CarFrontIcon, ClockIcon, GalleryHorizontalIcon, HelpCircleIcon,
  LayoutTemplateIcon, MailIcon, MegaphoneIcon, MessageSquareQuoteIcon, SparklesIcon, TagsIcon, TypeIcon, UsersIcon,
} from "lucide-react";
import type { BlockType } from "@/lib/sites/types";
import { BrandsBlock, FeaturedBlock, InventoryBlock } from "./stock-blocks";
import { ContactBlock, HoursBlock } from "./contact-blocks";
import { BlogPostsBlock, FaqBlock, GalleryBlock, RichTextBlock, TeamBlock, TestimonialsBlock } from "./content-blocks";
import { FinanceCalculator } from "./finance-calculator";
import { CtaBlock, HeroBlock, StatsBlock } from "./intro-blocks";
import { Section } from "./section";
import { num, str, type BlockDefinition, type BlockRenderProps, type FieldDef } from "./types";

const SORT_OPTIONS = [
  { value: "newest", label: "Newest first" },
  { value: "price-low", label: "Lowest price first" },
  { value: "price-high", label: "Highest price first" },
  { value: "year-newest", label: "Newest models first" },
];

const heading: FieldDef = { kind: "text", name: "heading", label: "Heading", max: 80 };
const eyebrow: FieldDef = { kind: "text", name: "eyebrow", label: "Small text above the heading", max: 40 };
const CURRENCY: Record<string, string> = { LK: "LKR", IN: "INR", AE: "AED", AU: "AUD", GB: "GBP", US: "USD" };

function FinanceCalculatorBlock({ block, context }: BlockRenderProps) {
  return (
    <Section heading={str(block.props, "heading")} subheading={str(block.props, "text")}>
      <FinanceCalculator
        interestRate={num(block.props, "interestRate", 14)}
        maxYears={num(block.props, "maxYears", 7)}
        downPaymentPercent={num(block.props, "downPaymentPercent", 30)}
        currency={CURRENCY[context.store.country] ?? "USD"}
      />
    </Section>
  );
}

/**
 * Every block a dealer can place (Factory: type -> definition). The editor builds its
 * palette and property forms from this; both the live site and the editor preview render
 * through the same components. site-service's BlockType validates the same props.
 */
export const BLOCKS: Record<BlockType, BlockDefinition> = {
  HERO: {
    type: "HERO", label: "Hero banner", description: "Big heading with buttons, over a photo or your colours", icon: LayoutTemplateIcon,
    group: "Intro", Render: HeroBlock,
    fields: [
      eyebrow,
      { kind: "text", name: "heading", label: "Heading", max: 80, required: true },
      { kind: "text", name: "subheading", label: "Subheading", max: 200, multiline: true },
      { kind: "choice", name: "background", label: "Behind the text", options: [
        { value: "brand", label: "Your colours" }, { value: "night", label: "Dark" }, { value: "cover", label: "Cover photo" },
      ] },
      { kind: "image", name: "image", label: "Background photo (instead)" },
      { kind: "number", name: "overlay", label: "Darken photo", min: 0, max: 80, step: 5, suffix: "%" },
      { kind: "text", name: "primaryLabel", label: "Main button text", max: 30 },
      { kind: "link", name: "primaryLink", label: "Main button link", help: "A page like /stock, or a full web address" },
      { kind: "text", name: "secondaryLabel", label: "Second button text", max: 30 },
      { kind: "link", name: "secondaryLink", label: "Second button link" },
      { kind: "choice", name: "align", label: "Alignment", options: [{ value: "left", label: "Left" }, { value: "center", label: "Centre" }] },
      { kind: "choice", name: "height", label: "Height", options: [{ value: "medium", label: "Medium" }, { value: "large", label: "Large" }] },
    ],
    defaults: { heading: "Welcome to our showroom", subheading: "Quality vehicles, honest prices.", background: "night", primaryLabel: "Browse stock", primaryLink: "/stock", align: "left", height: "medium" },
  },
  FEATURED: {
    type: "FEATURED", label: "Featured vehicles", description: "A few of your ads with a link to the full stock", icon: SparklesIcon,
    group: "Stock", Render: FeaturedBlock, usesAds: true,
    fields: [
      eyebrow,
      heading,
      { kind: "text", name: "subheading", label: "Subheading", max: 200 },
      { kind: "number", name: "limit", label: "How many", min: 2, max: 12 },
      { kind: "choice", name: "sort", label: "Which first", options: SORT_OPTIONS },
      { kind: "text", name: "linkLabel", label: "Link text", max: 30 },
      { kind: "link", name: "link", label: "Link to" },
    ],
    defaults: { heading: "Just arrived", limit: 6, sort: "newest", linkLabel: "See all vehicles", link: "/stock" },
  },
  INVENTORY: {
    type: "INVENTORY", label: "Stock list", description: "Your live ads, with make and sort filters", icon: CarFrontIcon,
    group: "Stock", Render: InventoryBlock, usesAds: true,
    fields: [
      eyebrow,
      heading,
      { kind: "number", name: "limit", label: "How many", min: 3, max: 48 },
      { kind: "boolean", name: "showFilters", label: "Show filters" },
      { kind: "choice", name: "sort", label: "Default order", options: SORT_OPTIONS },
    ],
    defaults: { heading: "Our stock", limit: 24, showFilters: true, sort: "newest" },
  },
  BRANDS: {
    type: "BRANDS", label: "Makes we sell", description: "The makes in your stock, linking to them", icon: TagsIcon,
    group: "Stock", Render: BrandsBlock,
    fields: [heading, { kind: "text", name: "text", label: "Text", max: 200 }],
    defaults: { heading: "Makes we sell" },
  },
  RICH_TEXT: {
    type: "RICH_TEXT", label: "Text", description: "Paragraphs, headings and lists", icon: TypeIcon,
    group: "Content", Render: RichTextBlock,
    fields: [
      heading,
      { kind: "text", name: "body", label: "Text", max: 5000, multiline: true, markdown: true, help: "## for a heading, - for a list, **bold**" },
      { kind: "choice", name: "align", label: "Alignment", options: [{ value: "left", label: "Left" }, { value: "center", label: "Centre" }] },
      { kind: "choice", name: "width", label: "Width", options: [{ value: "narrow", label: "Narrow" }, { value: "wide", label: "Wide" }] },
    ],
    defaults: { heading: "About us", body: "Tell visitors who you are and why they can trust you.", width: "narrow" },
  },
  GALLERY: {
    type: "GALLERY", label: "Photo gallery", description: "Your showroom, team or events", icon: GalleryHorizontalIcon,
    group: "Content", Render: GalleryBlock,
    fields: [
      heading,
      { kind: "number", name: "columns", label: "Columns", min: 2, max: 4 },
      { kind: "items", name: "images", label: "Photos", itemLabel: "Photo", max: 24, fields: [
        { kind: "image", name: "url", label: "Photo", required: true },
        { kind: "text", name: "caption", label: "Caption", max: 120 },
      ] },
    ],
    defaults: { heading: "Our showroom", columns: 3, images: [] },
  },
  TESTIMONIALS: {
    type: "TESTIMONIALS", label: "Testimonials", description: "What your customers say", icon: MessageSquareQuoteIcon,
    group: "Content", Render: TestimonialsBlock,
    fields: [
      eyebrow,
      heading,
      { kind: "items", name: "items", label: "Testimonials", itemLabel: "Testimonial", max: 12, fields: [
        { kind: "text", name: "quote", label: "Quote", max: 500, required: true, multiline: true },
        { kind: "text", name: "name", label: "Name", max: 60, required: true },
        { kind: "text", name: "detail", label: "Detail", max: 80 },
        { kind: "number", name: "rating", label: "Stars", min: 1, max: 5 },
      ] },
    ],
    defaults: { heading: "What our customers say", items: [{ quote: "Great service from start to finish.", name: "A happy customer", rating: 5 }] },
  },
  TEAM: {
    type: "TEAM", label: "Team", description: "The people buyers will meet", icon: UsersIcon,
    group: "Content", Render: TeamBlock,
    fields: [
      heading,
      { kind: "items", name: "members", label: "People", itemLabel: "Person", max: 12, fields: [
        { kind: "text", name: "name", label: "Name", max: 60, required: true },
        { kind: "text", name: "role", label: "Role", max: 60 },
        { kind: "image", name: "photo", label: "Photo" },
        { kind: "text", name: "phone", label: "Phone", max: 30 },
      ] },
    ],
    defaults: { heading: "Meet the team", members: [{ name: "Your name", role: "Owner" }] },
  },
  FAQ: {
    type: "FAQ", label: "Questions & answers", description: "Answer what buyers always ask", icon: HelpCircleIcon,
    group: "Content", Render: FaqBlock,
    fields: [
      eyebrow,
      heading,
      { kind: "items", name: "items", label: "Questions", itemLabel: "Question", max: 20, fields: [
        { kind: "text", name: "question", label: "Question", max: 200, required: true },
        { kind: "text", name: "answer", label: "Answer", max: 1000, required: true, multiline: true },
      ] },
    ],
    defaults: { heading: "Questions buyers ask", items: [{ question: "Do you accept trade-ins?", answer: "Yes, bring your vehicle along for a valuation." }] },
  },
  BLOG_POSTS: {
    type: "BLOG_POSTS", label: "Latest blog posts", description: "Your newest articles", icon: BookOpenIcon,
    group: "Content", Render: BlogPostsBlock,
    fields: [heading, { kind: "number", name: "limit", label: "How many", min: 1, max: 12 }],
    defaults: { heading: "From our blog", limit: 3 },
  },
  STATS: {
    type: "STATS", label: "Numbers", description: "Years in business, cars sold...", icon: BarChart3Icon,
    group: "Intro", Render: StatsBlock,
    fields: [
      eyebrow,
      heading,
      { kind: "items", name: "items", label: "Numbers", itemLabel: "Number", max: 6, fields: [
        { kind: "text", name: "value", label: "Value", max: 20, required: true },
        { kind: "text", name: "label", label: "Label", max: 60, required: true },
      ] },
    ],
    defaults: { items: [{ value: "10 yrs", label: "In business" }, { value: "500+", label: "Happy customers" }] },
  },
  CTA: {
    type: "CTA", label: "Call to action", description: "A coloured banner with a button", icon: MegaphoneIcon,
    group: "Intro", Render: CtaBlock,
    fields: [
      { kind: "text", name: "heading", label: "Heading", max: 80, required: true },
      { kind: "text", name: "text", label: "Text", max: 200 },
      { kind: "text", name: "buttonLabel", label: "Button text", max: 30 },
      { kind: "link", name: "buttonLink", label: "Button link" },
      { kind: "choice", name: "style", label: "Colour", options: [{ value: "primary", label: "Main colour" }, { value: "accent", label: "Accent colour" }, { value: "dark", label: "Dark" }] },
    ],
    defaults: { heading: "Ready for a test drive?", buttonLabel: "Contact us", buttonLink: "/contact", style: "primary" },
  },
  CONTACT: {
    type: "CONTACT", label: "Contact details", description: "Phone, WhatsApp, address and map from your profile", icon: MailIcon,
    group: "Contact", Render: ContactBlock,
    fields: [
      heading,
      { kind: "text", name: "text", label: "Text", max: 500, multiline: true },
      { kind: "boolean", name: "showMap", label: "Show a map (needs your location in the profile)" },
      { kind: "boolean", name: "showWhatsApp", label: "Show WhatsApp" },
    ],
    defaults: { heading: "Get in touch", showMap: true, showWhatsApp: true },
  },
  HOURS: {
    type: "HOURS", label: "Opening hours", description: "From your store profile", icon: ClockIcon,
    group: "Contact", Render: HoursBlock,
    fields: [heading, { kind: "text", name: "note", label: "Note", max: 200 }],
    defaults: { heading: "Opening hours" },
  },
  FINANCE_CALCULATOR: {
    type: "FINANCE_CALCULATOR", label: "Finance calculator", description: "Monthly payment estimate", icon: CalculatorIcon,
    group: "Contact", Render: FinanceCalculatorBlock,
    fields: [
      heading,
      { kind: "text", name: "text", label: "Text", max: 200 },
      { kind: "number", name: "interestRate", label: "Interest rate", min: 0, max: 40, step: 0.5, suffix: "% a year" },
      { kind: "number", name: "maxYears", label: "Longest term", min: 1, max: 10, suffix: "years" },
      { kind: "number", name: "downPaymentPercent", label: "Default down payment", min: 0, max: 90, step: 5, suffix: "%" },
    ],
    defaults: { heading: "Estimate your monthly payment", interestRate: 14, maxYears: 7, downPaymentPercent: 30 },
  },
};

export const BLOCK_GROUPS = ["Intro", "Stock", "Content", "Contact"] as const;
