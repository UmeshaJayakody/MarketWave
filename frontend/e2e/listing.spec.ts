import path from "node:path";
import { expect, test, type APIRequestContext, type Page } from "@playwright/test";

/**
 * The whole ad journey through the real stack (gateway, identity, listing, object storage,
 * Mailpit): a new seller posts an ad with a photo, a moderator approves it, and buyers find
 * it. Skipped when the backend is not running; start it with deploy/scripts/run-local.sh.
 */
const API = process.env.E2E_API_URL ?? "http://localhost:8080";
const MAILPIT = process.env.MAILPIT_URL ?? "http://localhost:8025";
const ADMIN = { email: process.env.ADMIN_EMAIL ?? "admin@marketwave.local", password: process.env.ADMIN_PASSWORD ?? "MarketWave-2026-dev" };
const PHOTO = path.join(__dirname, "../../deploy/scripts/fixtures/sample-car.jpg");

test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  const up = await request.get(`${API}/api/v1/taxonomy`).then((r) => r.ok()).catch(() => false);
  test.skip(!up, "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "one viewport is enough for the full journey");

async function confirmEmail(request: APIRequestContext, email: string) {
  await expect
    .poll(async () => (await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json()).messages_count, { timeout: 15_000 })
    .toBeGreaterThan(0);
  const { messages } = await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json();
  const message = await (await request.get(`${MAILPIT}/api/v1/message/${messages[0].ID}`)).json();
  const token = /verify-email\?token=([\w-]+)/.exec(message.Text)?.[1];
  expect(token, "verification link in the email").toBeTruthy();
  expect((await request.post(`${API}/api/v1/auth/verify-email`, { data: { token } })).status()).toBe(204);
}

async function signIn(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).not.toHaveURL(/\/login/);
}

test("a seller posts an ad, a moderator approves it, and buyers can find and save it", async ({ page, browser }) => {
  test.setTimeout(120_000);
  const stamp = Date.now();
  const email = `seller-${stamp}@example.com`;
  // Letters, not the raw timestamp: a long digit run reads as a phone number to moderation.
  const title = `2017 Toyota Aqua G e2e ${(stamp.toString(36) + Math.random().toString(36)).replace(/[^a-z]/g, "")}`;

  // A new seller with a confirmed email. Registering through page.request stores the
  // refresh cookie in this browser, so the app restores the session on load.
  const registered = await page.request.post(`${API}/api/v1/auth/register`, {
    data: { email, password: "Kandy-Lake-2026", firstName: "Nimal", country: "LK", city: "Kandy", phone: "077 123 4567", seller: true },
  });
  expect(registered.status()).toBe(201);
  await confirmEmail(page.request, email);

  // Step 1: the vehicle.
  await page.goto("/sell");
  await page.getByRole("button", { name: "Cars", exact: true }).click();
  await page.getByLabel("Make").selectOption({ label: "Toyota" });
  await expect(page.getByLabel("Model").locator("option", { hasText: "Aqua" })).toHaveCount(1);
  await page.getByLabel("Model").selectOption({ label: "Aqua" });
  await page.getByLabel("Year of manufacture").fill("2017");
  await page.getByLabel("Mileage (km)").fill("62000");
  await page.getByLabel("Fuel").selectOption({ label: "Hybrid" });
  await page.getByRole("button", { name: "Continue" }).click();

  // Step 2: details. The title is suggested from the vehicle.
  await expect(page.getByLabel("Title")).toHaveValue("2017 Toyota Aqua");
  await page.getByLabel("Title").fill(title);
  await page.getByLabel("Description").fill("One owner, full service history at Toyota Lanka. New hybrid battery in 2024.");
  await page.getByLabel("Air conditioning").check();
  await page.getByLabel(/^Price/).fill("6750000");
  await expect(page.getByText(/Buyers will see Rs\s?6,750,000/)).toBeVisible();
  await page.getByRole("button", { name: "Save and add photos" }).click();

  // Step 3: photos go straight to object storage; thumbnails are made in the background.
  await expect(page).toHaveURL(/\/seller\/ads\/[0-9a-f-]{36}\?step=photos/);
  const adId = /\/seller\/ads\/([0-9a-f-]{36})/.exec(page.url())![1];
  await page.getByLabel("Choose photos").setInputFiles(PHOTO);
  await expect(page.getByText("Cover")).toBeVisible({ timeout: 30_000 });
  await page.getByRole("button", { name: "Continue to review" }).click();

  // Step 4: review and submit. New sellers' first ads always get a human review.
  await expect(page.getByText("At least one photo")).toBeVisible();
  await page.getByRole("button", { name: "Submit for review" }).click();
  await expect(page.getByText("A moderator will review it shortly.")).toBeVisible();
  await expect(page.getByText("First ads from new sellers are checked by our team")).toBeVisible();

  // A moderator approves it from the review queue (separate browser session).
  const moderatorContext = await browser.newContext();
  const moderator = await moderatorContext.newPage();
  await signIn(moderator, ADMIN.email, ADMIN.password);
  await moderator.goto("/admin/moderation");
  const card = moderator.getByRole("listitem").filter({ hasText: title });
  const more = moderator.getByRole("button", { name: "Show more" });
  await expect(card.or(more).first()).toBeVisible();
  while (!(await card.isVisible()) && (await more.isVisible())) await more.click();
  await card.getByRole("button", { name: "Approve" }).click();
  await expect(moderator.getByText("Approved and published")).toBeVisible();
  await moderatorContext.close();

  // Buyers: the public page, server-rendered with structured data for search engines.
  const { slug } = await (await page.request.get(`${API}/api/v1/ads/${adId}`)).json();
  await page.goto(`/ads/${slug}`);
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  await expect(page.getByText(/Rs\s?6,750,000/).first()).toBeVisible();
  await expect(page.getByText("Air conditioning")).toBeVisible();
  expect(await page.locator('script[type="application/ld+json"]').textContent()).toContain('"@type":"Car"');
  await page.getByRole("button", { name: "Show phone number" }).click();
  await expect(page.getByRole("link", { name: "077 123 4567" })).toBeVisible();

  // ...in search, once search-service has indexed it (event -> outbox -> Kafka -> read model)...
  const word = title.split(" ").at(-1)!;
  await expect
    .poll(async () => (await (await page.request.get(`${API}/api/v1/search/ads?q=${word}`)).json()).items.length, { timeout: 30_000 })
    .toBe(1);
  // A URL no other test renders, so no cached page from a parallel run can get in the way.
  await page.goto(`/vehicles?brand=toyota&model=aqua&fuel=hybrid&q=${word}`);
  await expect(page.getByRole("heading", { level: 1, name: "Toyota Aqua for sale" })).toBeVisible();
  await expect(page.getByRole("link", { name: title })).toBeVisible();
  await expect(page.getByText("1 vehicle", { exact: true })).toBeVisible();

  // ...where buyers can save the search for alerts...
  await page.getByRole("button", { name: "Save search" }).click();
  await expect(page.getByLabel("Name")).toHaveValue("Toyota Aqua");
  await page.getByRole("dialog").getByRole("button", { name: "Save search" }).click();
  await expect(page.getByText(/Search saved/)).toBeVisible();
  await page.goto("/account/searches");
  await expect(page.getByText(`“${word}” · Toyota Aqua · Hybrid`)).toBeVisible();

  // ...and save it for later.
  await page.goto(`/ads/${slug}`);
  const sidebar = page.getByRole("complementary");
  await sidebar.getByRole("button", { name: "Save this ad" }).click();
  await expect(sidebar.getByRole("button", { name: "Remove from saved" })).toBeVisible();
  await page.goto("/account/saved");
  await expect(page.getByRole("link", { name: title })).toBeVisible();
});

test("the vehicles page keeps filters in the URL", async ({ page }) => {
  await page.goto("/vehicles");
  await page.getByRole("complementary", { name: "Filters" }).getByLabel("Category").selectOption("suvs");
  await expect(page).toHaveURL(/\/vehicles\?category=suvs/);
  await expect(page.getByRole("heading", { level: 1, name: "SUVs & Jeeps for sale" })).toBeVisible();

  await page.getByLabel("Sort by").selectOption({ label: "Price: low to high" });
  await expect(page).toHaveURL(/category=suvs.*sort=price-low|sort=price-low.*category=suvs/);
});

test("the search box suggests makes and models as you type", async ({ page }) => {
  await page.goto("/");
  const box = page.getByRole("combobox", { name: "Search vehicles" });
  await box.fill("toyota aq");
  await page.getByRole("option", { name: /Toyota Aqua/ }).click();
  await expect(page).toHaveURL(/\/vehicles\?brand=toyota&model=aqua$/);
  await expect(page.getByRole("heading", { level: 1, name: "Toyota Aqua for sale" })).toBeVisible();
});

test("keywords with a typo still find vehicles, and results can be seen on a map", async ({ page }) => {
  await page.goto("/vehicles?q=toyta%20aqua");
  await expect(page.getByText(/No exact matches for “toyta aqua”/)).toBeVisible();
  await expect(page.getByRole("link", { name: /Toyota Aqua/ }).first()).toBeVisible();

  await page.getByRole("link", { name: "Map" }).click();
  await expect(page).toHaveURL(/view=map/);
  await expect(page.getByRole("region", { name: "Map of results" })).toBeVisible();
  await expect(page.getByRole("region", { name: "Map of results" }).getByRole("button", { name: /ads in|Toyota Aqua/ }).first()).toBeVisible();
});

test("location search: ads within a radius of a city", async ({ page }) => {
  await page.goto("/vehicles?near=kandy&radiusKm=25&sort=nearest");
  await expect(page.getByRole("heading", { level: 1, name: "Vehicles for sale near Kandy" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Remove filter: Within 25 km of Kandy" })).toBeVisible();
  await expect(page.getByLabel("Sort by")).toHaveValue("nearest");
});
