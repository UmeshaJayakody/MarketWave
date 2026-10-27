# MarketWave frontend

Next.js 16 (App Router, Cache Components, Turbopack) app that serves both the marketplace and every dealer's
own website.

## Run

```bash
cp .env.example .env.local
npm install
npm run dev            # http://localhost:3000
```

Dealer sites work locally without DNS setup: open `http://<handle>.localhost:3000` (browsers resolve
`*.localhost` to 127.0.0.1) or the path fallback `http://localhost:3000/s/<handle>`. On a dealer's subdomain the
browser calls the API on that same address and `proxy.ts` passes it to the gateway, naming the site
(`X-MarketWave-Site`): its customers sign up and sign in there with accounts of the site's own (ADR 0023). Their pages
are `app/sites/[site]/(customer)`: `/login`, `/register`, password recovery and `/account/...`; shared components find
the site and its paths through `lib/sites/customer.tsx`.

| Script | What it does |
|--------|--------------|
| `npm run typecheck` | Generates route types (`PageProps`, `LayoutProps`) and runs `tsc`; stop `npm run dev` first, or use `npx tsc --noEmit` while it runs (generating types under a running dev server can leave it reloading in a loop: delete `.next/dev` to recover) |
| `npm run lint` | ESLint (Next.js rules) |
| `npm test` | Vitest unit tests (`src/**/*.test.ts(x)`) |
| `npm run e2e` | Playwright tests in `e2e/` on desktop and mobile viewports |
| `npm run build` | Production build (`output: "standalone"` for the Docker image) |

## Structure

```
src/
  proxy.ts                 host-based routing: {handle}.<root-domain> and /s/{handle} -> /sites/{handle}/...
  app/
    (marketplace)/         marketplace pages with the MarketWave header and footer
    (auth)/                sign-in, sign-up and password pages, with their own photo layout
    (messages)/            messages, full height, header only
    (editor)/              the dealer site editor, full screen
    sites/[site]/[[...path]]  dealer website renderer (reached only via proxy rewrites)
  blocks/                  dealer site blocks, their registry and the site frame (SiteShell)
  components/ui/           design-system primitives (Radix + Tailwind, styled only through CSS variables)
  components/layout/       marketplace chrome: header, footer, loading screen
  lib/tenancy.ts           pure tenant resolution shared by proxy.ts, unit tested
```

Colors, radius and fonts are CSS variables in `src/app/globals.css`. Dealer sites override the same variables, so one
component library renders the marketplace and every dealer's branded site. The rules (tokens, heading scales, which
effects are allowed) and the component catalogue are in [`docs/design.md`](../docs/design.md).
