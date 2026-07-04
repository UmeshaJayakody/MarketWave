# 0012. Dealer sites are one validated document with immutable published versions

- Status: Accepted
- Date: 2026-06-28

## Context

A dealer's website is built in the editor from pages and blocks (hero, inventory, opening hours, FAQ, ...). The editor
autosaves every few seconds, two staff members can have it open at once, a dealer must be able to undo a bad publish,
and every visitor request renders the published site. The content is also untrusted: it is typed by dealers and
served on the platform's domain.

The original design stored a single mutable row per store (`store_page_configs`) with a colour, section toggles and a
`custom_js` field. That gives no history, no draft/live split and a stored-XSS hole.

## Decision

- **One JSON document per site**, not a table per block type: `{schemaVersion, theme, pages[{slug, title, seo,
  blocks[{id, type, props}]}], footer}` in a JSONB column. The editor loads, edits and saves the whole document; the
  renderer reads the whole document. Blocks are added in code without migrations.
- **The server validates the same block contract the editor uses.** `BlockType` lists every block's fields as
  `FieldSpec`s (text with length limits, link, image, colour, choice, number, boolean, item lists). The validator walks
  the document, keeps only known properties, lowercases hex colours, range-checks numbers, checks links
  (http/https/mailto/tel or a site path, never `javascript:` or `//host`), and limits pages, blocks and total size. A
  rejected save returns every violation with its JSON path, so the editor can show them all.
- **Draft and published are separate.** `sites.draft` is what the editor changes. Saves use optimistic locking: the
  client sends `If-Match` with the version it loaded, and a stale write gets `409 STALE_VERSION` instead of silently
  overwriting a colleague's work. Undo/redo lives in the browser (Command pattern; typing in one field merges into one
  step).
- **Publishing copies the draft into an immutable `site_versions` row** (Memento) and points
  `sites.published_version_id` at it. Rollback restores an old version into the draft and publishes that as a new
  version, so history only grows and every visitor-visible state stays reproducible.
- **Push invalidation.** After the publish transaction commits, site-service evicts its Redis entry for the site and
  calls the frontend's `/api/revalidate` with a shared secret, which expires the `site:{handle}` cache tag. Visitors
  see the new version on their next request; until something changes, pages are served from cache (Redis in
  site-service with jittered TTLs and per-replica single flight, `use cache` in Next.js).
- **No custom JavaScript or raw HTML** ([ADR 0008](0008-no-custom-javascript-on-dealer-sites.md)); blog posts use a
  small Markdown subset rendered as React elements.

## Consequences

- A site is one read (`published_version_id` → document) and one cache entry; rendering does not join block tables.
- The block contract exists twice, in Java (validation) and TypeScript (editor and renderer). A test runs every
  starter template through the validator, and the e2e suite saves and publishes through the real API; a shared
  generated schema would remove the duplication if the block library grows a lot.
- Whole-document saves send a few kilobytes per autosave. Fine at this size (documents are capped at 200,000
  characters); JSON Patch would cut it if collaborative editing ever needs it.
- If the revalidation call fails (frontend down, network), the site catches up when the cached entry expires (hours,
  not forever). The webhook is fire-and-forget after commit, so it can never roll back a publish.
