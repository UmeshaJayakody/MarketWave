import { expect, test } from "@playwright/test";
import { ADMIN, API, backendUp, PHOTO, signIn, uniqueWord, verifiedSeller } from "./support";

/**
 * The whole ad journey through the real stack (gateway, identity, listing, object storage,
 * Mailpit): a new seller posts an ad with a photo, a moderator approves it, and buyers find
 * it. Skipped when the backend is not running; start it with deploy/scripts/run-local.sh.
 */

test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "one viewport is enough for the full journey");

test("a seller posts an ad, a moderator approves it, and buyers can find and save it", async ({ page, browser }) => {
  test.setTimeout(120_000);
  const title = `2017 Toyota Aqua G e2e ${uniqueWord()}`;

  // A new seller with a confirmed email, signed in to this browser.
  await verifiedSeller(page);

  // Step 1: the vehicle.
  await page.goto("/sell");
  // The category is a radio button drawn as a card: click the card, as a person would.
  await page.locator("label", { has: page.getByRole("radio", { name: "Cars", exact: true }) }).click();
  await expect(page.getByRole("radio", { name: "Cars", exact: true })).toBeChecked();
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
  // The assistant drafts a description from the details (a language model's, or a template without one).
  await page.getByRole("button", { name: "Write it for me" }).click();
  await expect(page.getByLabel("Description")).toHaveValue(/Aqua/, { timeout: 20_000 });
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
  // Submitting waits for the AI scam check when a model is configured (at most its timeout).
  await expect(page.getByText("A moderator will review it shortly.")).toBeVisible({ timeout: 20_000 });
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
