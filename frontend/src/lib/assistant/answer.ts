/**
 * The little Markdown an answer is written in: paragraphs, "- " and "1. " lists, **bold** and
 * [links](/path). Only MarketWave's own pages are links (a path starting with "/"); anything
 * else stays text. A bare page path the model wrote without a link ("/ads/2019-aqua-3f9c1a")
 * becomes one. Parsed into plain data, drawn as React elements: nothing becomes HTML.
 */
export type Inline =
  | { type: "text"; text: string }
  | { type: "bold"; text: string }
  | { type: "link"; text: string; href: string };

export type Block =
  | { type: "paragraph"; lines: Inline[][] }
  | { type: "list"; ordered: boolean; items: Inline[][] };

const PAGES = "ads|compare|stations|rentals|trips|guides|dealers|preorders|account|seller|sell|pricing|vehicles|wanted|auctions";
const INLINE = new RegExp(
  String.raw`\*\*([^*]+)\*\*|\[([^\]]+)\]\(([^)\s]+)\)|(?<![\w/.])(/(?:${PAGES})(?:[/?][^\s)\]]*)?)`,
  "g",
);

export function parseAnswer(text: string): Block[] {
  return text.replace(/\r\n/g, "\n").split(/\n{2,}/).map((block) => block.trim()).filter(Boolean).map((block) => {
    const lines = block.split("\n").map((line) => line.trim()).filter(Boolean);
    if (lines.every((line) => /^[-*•] /.test(line))) {
      return { type: "list", ordered: false, items: lines.map((line) => inline(line.slice(2))) };
    }
    if (lines.every((line) => /^\d+[.)] /.test(line))) {
      return { type: "list", ordered: true, items: lines.map((line) => inline(line.replace(/^\d+[.)] /, ""))) };
    }
    return { type: "paragraph", lines: lines.map(inline) };
  });
}

export function inline(text: string): Inline[] {
  const parts: Inline[] = [];
  let at = 0;
  for (const match of text.matchAll(INLINE)) {
    const start = match.index ?? 0;
    if (start > at) parts.push({ type: "text", text: text.slice(at, start) });
    const [whole, bold, label, href, bare] = match;
    if (bold !== undefined) {
      parts.push({ type: "bold", text: bold });
    } else if (label !== undefined) {
      parts.push(href.startsWith("/") && !href.startsWith("//") ? { type: "link", text: label, href } : { type: "text", text: label });
    } else if (bare !== undefined) {
      // A full stop or comma after a path ends the sentence, not the path.
      const path = bare.replace(/[.,;:!?]+$/, "");
      parts.push({ type: "link", text: path, href: path });
      if (path.length < bare.length) parts.push({ type: "text", text: bare.slice(path.length) });
    } else {
      parts.push({ type: "text", text: whole });
    }
    at = start + whole.length;
  }
  if (at < text.length) parts.push({ type: "text", text: text.slice(at) });
  return parts;
}
