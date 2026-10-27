import { defineConfig, devices } from "@playwright/test";

/**
 * End-to-end tests against a running app. Locally: `npm run dev` (plus the backend for
 * flows that need data) and `npm run e2e`. Dealer sites are tested on *.localhost, which
 * browsers resolve to 127.0.0.1 without any hosts-file change.
 */
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  // Locally the whole backend and the AI models share one machine: more workers make the
  // flows slow enough to miss their waits.
  workers: process.env.CI ? undefined : 2,
  retries: process.env.CI ? 2 : 0,
  reporter: process.env.CI ? "github" : "list",
  use: {
    baseURL: process.env.E2E_BASE_URL ?? "http://localhost:3000",
    trace: "on-first-retry",
  },
  projects: [
    { name: "desktop", use: { ...devices["Desktop Chrome"] } },
    { name: "mobile", use: { ...devices["Pixel 7"] } },
  ],
  webServer: process.env.E2E_BASE_URL
    ? undefined
    : { command: "npm run dev", url: "http://localhost:3000", reuseExistingServer: true, timeout: 120_000 },
});
