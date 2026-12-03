import { expect, test, type Page } from "@playwright/test";
import { ADMIN, API, backendUp, signIn, verifiedSeller } from "./support";

/**
 * Every page, at the desktop and phone sizes of the two projects: it loads without console
 * errors, nothing scrolls sideways, and it has exactly one main heading. Pages with an id in
 * the address use the first ad, guide, wanted request and dealer the API returns.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

const PUBLIC = [
  "/", "/vehicles", "/auctions", "/dealers", "/dealers/join", "/wanted", "/guides", "/stations", "/stations/ev-charging",
  "/stations/service", "/rentals", "/rentals/owners", "/trips", "/trips/buses", "/compare", "/about", "/contact", "/pricing",
  "/terms", "/privacy", "/login", "/register", "/forgot-password",
];
const SIGNED_IN = [
  "/account", "/account/saved", "/account/searches", "/account/garage", "/account/wanted", "/account/preorders",
  "/account/notifications", "/account/settings", "/account/security", "/account/bookings", "/account/stations",
  "/account/stations/new", "/account/rentals", "/account/rentals/profile", "/account/rentals/requests", "/account/rentals/vehicles/new",
  "/account/rentals/crew", "/account/rentals/trip-requests", "/account/rentals/buses/new", "/account/trips", "/account/trips/new",
  "/account/rental-bookings", "/seller", "/seller/ads", "/seller/preorders",
  "/seller/store", "/seller/billing", "/sell", "/wanted/new", "/messages",
];
const ADMIN_PAGES = ["/admin/moderation", "/admin/reports", "/admin/stations", "/admin/rentals", "/admin/guides", "/admin/guides/new", "/admin/pricing"];

/**
 * Messages that aren't a page's fault: the signed-out session check answers 401 by design,
 * and the dev server's own chatter.
 */
const EXPECTED = [/status of 401/, /\[HMR\]/, /\[Fast Refresh\]/, /Download the React DevTools/];

async function check(page: Page, url: string) {
  const errors: string[] = [];
  const onConsole = (message: { type(): string; text(): string }) => {
    if (message.type() === "error" && !EXPECTED.some((pattern) => pattern.test(message.text()))) errors.push(message.text());
  };
  const onError = (error: Error) => errors.push(error.message);
  page.on("console", onConsole);
  page.on("pageerror", onError);
  try {
    await page.goto(url);
    // Signed-in pages render after the session check: wait for the page's heading.
    await expect(page.locator("h1:visible").first(), `${url}: a main heading`).toBeVisible({ timeout: 20_000 });
    await page.waitForLoadState("load");
    expect.soft(await page.locator("h1:visible").count(), `${url}: exactly one main heading`).toBe(1);
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect.soft(overflow, `${url}: nothing scrolls sideways`).toBeLessThanOrEqual(0);
    expect.soft(errors, `${url}: console errors`).toEqual([]);
  } finally {
    page.off("console", onConsole);
    page.off("pageerror", onError);
  }
}

test("public pages", async ({ page, request }) => {
  test.setTimeout(300_000);
  const [ads, guides, wanted, stores] = await Promise.all([
    request.get(`${API}/api/v1/search/ads?limit=1`).then((r) => r.json()),
    request.get(`${API}/api/v1/blog/guides?size=1`).then((r) => r.json()),
    request.get(`${API}/api/v1/wanted`).then((r) => r.json()),
    request.get(`${API}/api/v1/stores?limit=1`).then((r) => r.json()),
  ]);
  const dynamic = [
    ads.items[0] && `/ads/${ads.items[0].slug}`,
    guides.items[0] && `/guides/${guides.items[0].slug}`,
    wanted[0] && `/wanted/${wanted[0].id}`,
    stores[0] && `http://${stores[0].handle}.localhost:3000/`,
    // A dealer's own sign-in pages, in its frame.
    stores[0] && `http://${stores[0].handle}.localhost:3000/login`,
    stores[0] && `http://${stores[0].handle}.localhost:3000/register`,
  ].filter(Boolean) as string[];
  for (const url of [...PUBLIC, ...dynamic]) await check(page, url);
});

test("signed-in pages", async ({ page }) => {
  test.setTimeout(300_000);
  await verifiedSeller(page);
  for (const url of SIGNED_IN) await check(page, url);
});

test("admin pages", async ({ page }) => {
  test.setTimeout(300_000);
  await signIn(page, ADMIN.email, ADMIN.password);
  for (const url of ADMIN_PAGES) await check(page, url);
});
