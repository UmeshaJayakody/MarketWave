# Visual design

The marketplace's look, the rules that keep it consistent, and where they live in the code.
Dealer websites share the components and take their colours, font and corners from their own
theme.

## The look

- **White carries content; dark is for photography.** Pages are white, with `subtle` bands
  (#f6f6f4) to separate sections. Near-black `night` bands are kept for photography and big
  moments only: the home hero slider, the feature band, the dealer join hero, the closing call
  to action and the footer. Every night band has a 1px brand hairline on its edge.
- **Orange is for action, not reading.** `--primary` (#be3f0c, 4.5:1 on white) is for buttons,
  links and eyebrows. `--brand` (#ff5a1f) is for the logo, indicators, hairlines and the glow
  on dark surfaces. Prices always use the text colour (`<Price>`), never orange. In dark mode
  the orange is brighter (#ff6a33) and buttons take dark text.
- **Square corners.** `--radius` is 0 on the marketplace, and every radius in the scale
  derives from it, so `rounded-*` classes draw square corners here and the dealer's corners on
  their site.
- **Type.** Hanken Grotesk for everything; Geist Mono with tabular figures for indices,
  counters and statistics ("01 / 05").

## Tokens

All colours are CSS variables in `frontend/src/app/globals.css` (`:root` for light, `.dark`
for dark), exposed to Tailwind through `@theme inline`. Components use tokens only, never
hex values.

| Token | Light | Dark | Use |
|---|---|---|---|
| `background`, `card` | #ffffff | #111214, #18191c | page and card surfaces |
| `subtle` | #f6f6f4 | #141517 | quiet bands, table heads, image placeholders |
| `muted` / `muted-foreground` | #f1f1ef / #5c5e64 | #1f2023 / #a2a3a9 | secondary surfaces and text |
| `border` / `border-strong` | #e7e7e4 / #d0d0cc | #26272b / #3a3b40 | hairlines; inputs and empty states |
| `primary` | #be3f0c | #ff6a33 | buttons, links, eyebrows |
| `primary-text` | falls back to `primary` | | orange as text; dealer sites set a readable shade |
| `brand` | #ff5a1f | #ff6a33 | logo, indicators, hairlines, glow |
| `night`, `night-subtle` | #0e0f10, #c9c8c2 | #060607 | dark bands and their secondary text |
| `--overlay-shadow` | | | the only shadow (`shadow-overlay`) |
| `--header-h` | 64px | | the header's height, for the hero and sticky offsets |

Utilities in the same file:

- `night` turns a section into a dark band: inside it the tokens switch to the night palette,
  so cards, borders, inputs and buttons need no dark variants. `night-tokens` switches the
  tokens without painting a background.
- `day` is a light island inside a dark band (the hero's search slab).
- `hairline-brand` draws the 1px brand line along the top; `glow-brand` adds the one radial
  glow, placed with `--glow-x` / `--glow-y`.
- `rounded-pill` is for chips and avatars: square here, round on a dealer site with round
  corners.

The `dark:` variant follows the marketplace's `.dark` class, except inside an element with
`data-mode`: a dealer site's light or dark wins over the visitor's marketplace theme.

## Headings and labels

Four heading scales, and only these:

| Scale | Where |
|---|---|
| `display` | the home hero only; sized by the window's height as well as its width |
| `title` | page H1s and marketing H2s |
| `heading` | H2s inside the app (account, selling, admin) |
| plain semibold | H3 |

`eyebrow` is the small orange caps line above a heading; `caps` is the only label style
(field labels, table heads). Every page has exactly one H1 (`e2e/routes.spec.ts` checks).

## Effects

Allowed, all under `motion-safe:`:

- The hero's slow zoom (1.0 to 1.06) with a 1s crossfade between slides.
- Card photos growing to 1.03 on hover; buttons moving down 1px while pressed.
- A frosted header only while it floats over the home hero.
- `shadow-overlay` on things that float: dialogs, sheets, menus, popovers, toasts, suggestions,
  the mobile call bar, something being dragged.

Not used:

- Fading or sliding in on scroll (it leaves sections cut off at the edge of the window),
  parallax, count-up numbers.
- Gradient text, multi-colour gradients, shadows on cards.
- Hex colours in components.

## Components

One component for each job, in `frontend/src/components/ui/` unless noted. Reach for these
before writing markup by hand.

| Component | For |
|---|---|
| `Button` | every button: `type` defaults to `button` (forms say `submit`); `pending` shows a spinner and keeps the width; variants include `accent` and `onImage` |
| `OptionCard` | a choice drawn as a card around a real radio or checkbox; `aside` for a price, `media` for a picture across the top |
| `Chip`, `ChipGroup`, `ChipRemove` | tags, choices (selected through `aria-pressed` or `aria-current`) and removable filters |
| `SegmentedControl`, `SegmentedLinks` | one of a few views or modes; the links version when each view has its own address |
| `QueryState`, `QueryError` | anything fetched in the browser: loading (the logo loader), then failed (with Try again), then empty, then the content |
| `EmptyState`, `CtaPanel` | "nothing here yet" with one thing to do; a quiet band inviting something bigger |
| `Price`, `StatusBadge` / `AdStatusBadge` | prices in the text colour with tabular figures; one colour per status everywhere |
| `StatTile`, `ThumbRow`, `BackLink`, `Band` | a number with its label; a list row with a photo; "← Back to …"; a plain, subtle or night section |
| `PageHeader`, `SectionHeading`, `BlockHeading` (`headings.tsx`) | the subtle band at the top of a page; marketing section titles; H2s inside the app |
| `FormField`, `describedBy` | label, control and hint or error, wired for screen readers |
| `ConfirmDialog`, `Dialog`, `Sheet` | confirmations (with progress); dialogs and side panels, always with a description |
| `AppToaster` | toasts in the site's theme, below the header |
| `LogoLoader` (`components/layout`) | every loading state, from whole pages (`page`) to a list or panel (`section`) and a line's worth (`small`): the logo mark drawing itself, no text, shown after 400 ms so quick loads never flash it; a plain ring on dealer sites (`neutral` before the site is known). No skeletons |
| `useUnsavedChangesGuard` (`lib/`) | asks before leaving a form with unsaved changes |

## Dealer sites

A dealer's site is rendered by `frontend/src/blocks/` inside `SiteShell`, whose root carries
the theme from `frontend/src/lib/sites/theme.ts` as CSS variables:

- **Every token is replaced.** The site gets the marketplace's neutrals for its light or dark
  mode, its own main and accent colours, and its own versions of the night bands, borders,
  shadow and chart colour, so no marketplace orange shows through. The accent plays the
  brand's part on dark surfaces.
- **Readable by construction.** Text on a dealer's colour is white or near-black, whichever
  contrasts more (`readableOn`). Links and eyebrows use `--primary-text`, the nearest shade of
  the main colour that reaches 4.5:1 on the page (`textSafe`), so a pale yellow brand still
  gives readable links.
- **The site's own mode.** The root has `data-mode="light|dark"`, so `dark:` styles follow
  the dealer's choice rather than the visitor's marketplace theme, and the browser's toolbar
  takes the site's background colour.
- **Fonts and corners.** Hanken Grotesk (the MarketWave template's), Inter, Poppins,
  Montserrat or Playfair, loaded in `blocks/fonts.ts`; corners from square to pill through
  `--radius`.
- **Blocks.** `blocks/section.tsx` gives every block the same spacing, an optional eyebrow and
  heading, and a plain, subtle or night tone. The hero shows its own photo, the store's cover,
  a night band with a glow, or the dealer's colours, in that order. The registry
  (`blocks/registry.tsx`) lists each block's editable fields; site-service validates the same
  fields.

New stores start from the MarketWave template: the marketplace's look in the dealer's name.

## Charts

The price history on ad pages (`src/components/listings/price-history-chart.tsx`) draws one
2px line (the monthly average) over a 10% wash (the middle half of asking prices), with this
ad's price as a ringed dot and direct labels at the latest month. The chart colour
(`--chart`, #e8500f light, #f05a1c dark) was checked for contrast and colour-vision
deficiencies against both surfaces. Hover, or focus and use the arrow keys, reads a month;
"Show the numbers" has the same data as a table. On a dealer site the chart takes the
dealer's main colour.
