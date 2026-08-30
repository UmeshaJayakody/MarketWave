# Visual design

The marketplace's look, and where it lives in the code. Dealer websites keep their own theme
(colours, font, corners) and only share the components.

## The look

- **Two surfaces.** Warm cream pages (`--background` #efede6, cards #f8f7f2) and near-black
  bands (`--night` #0e0f10) for the header, the hero, feature sections and the footer. Dark mode
  turns the cream pages dark too.
- **One orange.** `--brand` (#ff5a1f) for the logo and accents on dark surfaces. Text and
  buttons on cream use a deeper orange (`--primary` #be3f0c) that keeps 4.5:1 contrast; in dark
  mode the orange is brighter (#ff6a33) with dark button text.
- **Square corners and hairlines.** `--radius` is 0 on the marketplace; borders, not shadows,
  separate things.
- **Type.** Hanken Grotesk. Big, tight headings (`display`, `title`), small orange caps above
  them (`eyebrow`), small caps for field labels (`caps`).

## In the code

| Where | What |
|---|---|
| `src/app/globals.css` | tokens (light, `.dark`), the radius scale (all derived from `--radius`), and the utilities `night`, `eyebrow`, `display`, `title`, `caps`, `rounded-pill` |
| `night` utility | a dark band: switches the tokens inside it to the night palette, so cards, borders, inputs and buttons need no dark variants |
| `rounded-pill` | chips and avatars: square on the marketplace, round on a dealer site whose theme has round corners |
| `src/components/ui/headings.tsx` | `PageHeader` (top of a page), `SectionHeading` (eyebrow + big title + aside), `BlockHeading` |
| `src/components/layout/side-nav.ts` | the side navigation of the account, selling and admin areas |
| `src/components/layout/logo.tsx` | the mark (takes the current colour) and the wordmark |
| `src/lib/sites/theme.ts` | a dealer's theme as the same variables, set on their site's root |
| `public/images` | photos used by the marketplace pages; sources in `public/images/CREDITS.md` |

## Charts

The price history on ad pages (`src/components/listings/price-history-chart.tsx`) draws one
2px line (the monthly average) over a 10% wash (the middle half of asking prices), with this
ad's price as a ringed dot and direct labels at the latest month. The chart colour
(`--chart`, #e8500f light, #f05a1c dark) was checked for contrast and colour-vision
deficiencies against both surfaces. Hover, or focus and use the arrow keys, reads a month;
"Show the numbers" has the same data as a table.
