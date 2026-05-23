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
`*.localhost` to 127.0.0.1) or the path fallback `http://localhost:3000/s/<handle>`.

| Script | What it does |
|--------|--------------|
| `npm run typecheck` | Generates route types (`PageProps`, `LayoutProps`) and runs `tsc` |
| `npm run lint` | ESLint (Next.js rules) |
| `npm test` | Vitest unit tests (`src/**/*.test.ts(x)`) |
| `npm run e2e` | Playwright tests in `e2e/` on desktop and mobile viewports |
| `npm run build` | Production build (`output: "standalone"` for the Docker image) |

## Structure

```
src/
  proxy.ts                 host-based routing: {handle}.<root-domain> and /s/{handle} -> /sites/{handle}/...
  app/
    (marketplace)/         marketplace pages with the MarketWave header/footer
    sites/[site]/[[...path]]  dealer website renderer (reached only via proxy rewrites)
  components/ui/           design-system primitives (Radix + Tailwind, styled only through CSS variables)
  components/layout/       marketplace chrome
  lib/tenancy.ts           pure tenant resolution shared by proxy.ts, unit tested
```

Colors, radius and fonts are CSS variables in `src/app/globals.css`. Dealer sites override the same variables, so one
component library renders the marketplace and every dealer's branded site.
