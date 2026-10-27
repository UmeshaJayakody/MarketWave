import { describe, expect, it } from "vitest";
import {
  addBlock, addPage, emptyHistory, execute, moveBlock, redo, removeBlock, removePage, setTheme, undo, updateBlockProps,
} from "./commands";
import type { SiteDocument } from "./types";

const doc: SiteDocument = {
  schemaVersion: 1,
  theme: { primary: "#1d4ed8", accent: "#f59e0b", mode: "light", font: "inter", radius: "md" },
  pages: [{
    slug: "", title: "Home", showInNav: true, seo: {},
    blocks: [
      { id: "hero", type: "HERO", props: { heading: "Welcome" } },
      { id: "faq", type: "FAQ", props: {} },
    ],
  }],
  footer: {},
};

const ids = (document: SiteDocument) => document.pages[0].blocks.map((b) => b.id);

describe("site editor commands", () => {
  it("adds, moves and removes blocks, and undoes each", () => {
    let state = { history: emptyHistory(), document: doc };
    state = execute(state.history, state.document, addBlock(0, 1, { id: "cta", type: "CTA", props: { heading: "Call" } }), 0);
    expect(ids(state.document)).toEqual(["hero", "cta", "faq"]);
    state = execute(state.history, state.document, moveBlock(0, 0, 2), 5000);
    expect(ids(state.document)).toEqual(["cta", "faq", "hero"]);
    state = execute(state.history, state.document, removeBlock(state.document, 0, "faq"), 10000);
    expect(ids(state.document)).toEqual(["cta", "hero"]);

    state = undo(state.history, state.document)!;
    expect(ids(state.document)).toEqual(["cta", "faq", "hero"]);
    state = undo(state.history, state.document)!;
    state = undo(state.history, state.document)!;
    expect(state.document).toEqual(doc);
    expect(undo(state.history, state.document)).toBeNull();

    state = redo(state.history, state.document)!;
    expect(ids(state.document)).toEqual(["hero", "cta", "faq"]);
  });

  it("never mutates the document it was given", () => {
    const before = structuredClone(doc);
    execute(emptyHistory(), doc, removeBlock(doc, 0, "hero"));
    expect(doc).toEqual(before);
  });

  it("merges a burst of edits to one field into a single undo step", () => {
    let state = { history: emptyHistory(), document: doc };
    let props = doc.pages[0].blocks[0].props;
    for (const [i, heading] of ["W", "We", "Wel"].entries()) {
      const next = { ...props, heading };
      state = execute(state.history, state.document, updateBlockProps(0, "hero", props, next), 100 * i);
      props = next;
    }
    expect(state.history.past).toHaveLength(1);
    expect(state.document.pages[0].blocks[0].props.heading).toBe("Wel");
    expect(undo(state.history, state.document)!.document.pages[0].blocks[0].props.heading).toBe("Welcome");
  });

  it("does not merge edits further apart than a second, or to different fields", () => {
    let state = { history: emptyHistory(), document: doc };
    state = execute(state.history, state.document, setTheme(doc.theme, { ...doc.theme, primary: "#000000" }), 0);
    state = execute(state.history, state.document, setTheme(state.document.theme, { ...state.document.theme, primary: "#111111" }), 5000);
    expect(state.history.past).toHaveLength(2);
  });

  it("adds and removes pages", () => {
    const page = { slug: "about", title: "About", showInNav: true, seo: {}, blocks: [] };
    let state = execute(emptyHistory(), doc, addPage(page));
    expect(state.document.pages.map((p) => p.slug)).toEqual(["", "about"]);
    state = execute(state.history, state.document, removePage(state.document, 1));
    expect(state.document.pages).toHaveLength(1);
    expect(undo(state.history, state.document)!.document.pages[1].title).toBe("About");
  });
});
