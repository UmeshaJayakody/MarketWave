import { describe, expect, it } from "vitest";
import { inline, parseAnswer } from "./answer";
import { readEvents } from "./stream";

describe("answers", () => {
  it("links MarketWave's pages and nothing else", () => {
    expect(inline("See [the Aqua](/ads/2018-aqua-a1b2c3) or [elsewhere](https://evil.example).")).toEqual([
      { type: "text", text: "See " },
      { type: "link", text: "the Aqua", href: "/ads/2018-aqua-a1b2c3" },
      { type: "text", text: " or " },
      { type: "text", text: "elsewhere" },
      { type: "text", text: "." },
    ]);
    expect(inline("[sneaky](//evil.example)")).toEqual([{ type: "text", text: "sneaky" }]);
  });

  it("turns a bare page path into a link, leaving the full stop", () => {
    expect(inline("Details at /preorders/01a17ec6-fccb.")).toEqual([
      { type: "text", text: "Details at " },
      { type: "link", text: "/preorders/01a17ec6-fccb", href: "/preorders/01a17ec6-fccb" },
      { type: "text", text: "." },
    ]);
    // Not part of a word or an address.
    expect(inline("km/ads and https://x.lk/ads/a")).toEqual([{ type: "text", text: "km/ads and https://x.lk/ads/a" }]);
  });

  it("reads bold, lists and paragraphs", () => {
    expect(parseAnswer("**Two** found:\n\n- First\n- Second\n\n1. One\n2. Two")).toEqual([
      { type: "paragraph", lines: [[{ type: "bold", text: "Two" }, { type: "text", text: " found:" }]] },
      { type: "list", ordered: false, items: [[{ type: "text", text: "First" }], [{ type: "text", text: "Second" }]] },
      { type: "list", ordered: true, items: [[{ type: "text", text: "One" }], [{ type: "text", text: "Two" }]] },
    ]);
  });
});

describe("the answer stream", () => {
  it("returns whole events and keeps the one still arriving", () => {
    const { events, rest } = readEvents(
      'event:conversation\ndata:{"id":"c1","title":"Hi"}\n\nevent:text\ndata:{"text":"Hel"}\n\nevent:te',
    );
    expect(events).toEqual([
      { event: "conversation", data: { id: "c1", title: "Hi" } },
      { event: "text", data: { text: "Hel" } },
    ]);
    expect(rest).toBe("event:te");
  });

  it("skips what it can't read", () => {
    expect(readEvents("event:text\ndata:{broken\n\n: a comment\n\n").events).toEqual([]);
  });
});
