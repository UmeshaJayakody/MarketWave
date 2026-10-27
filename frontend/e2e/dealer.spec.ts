import { expect, test, type APIRequestContext } from "@playwright/test";
import { accessToken, API, backendUp, createLiveAd, uniqueWord, untilSearchable, verifiedSeller } from "./support";

/**
 * Dealer websites against the real stack: onboarding, the page builder, publishing,
 * host-based routing (subdomain and /s/ path), and store ads flowing onto the site.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "the editor needs a desktop screen");

const handleOf = (name: string) => name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");

/** A store with a published site, created through the API. */
async function publishedStore(request: APIRequestContext, token: string, name: string, templateId = "minimal") {
  const auth = { Authorization: `Bearer ${token}` };
  const created = await request.post(`${API}/api/v1/stores`, {
    headers: auth, data: { name, handle: handleOf(name), city: "Kandy", phone: "081 222 3333", templateId },
  });
  expect(created.status()).toBe(201);
  const storeId: string = (await created.json()).store.id;
  expect((await request.post(`${API}/api/v1/stores/${storeId}/site/publish`, { headers: auth, data: {} })).ok()).toBe(true);
  return { storeId, handle: handleOf(name) };
}

test("a dealer opens a store, builds the website in the editor and publishes it", async ({ page }) => {
  test.setTimeout(120_000);
  await verifiedSeller(page);
  const name = `Lanka Auto ${uniqueWord()}`;

  // Onboarding: the web address follows the name and is checked as you type.
  await page.goto("/dealers/join");
  await page.getByLabel("Store name").fill(name);
  await expect(page.getByLabel("Web address")).toHaveValue(handleOf(name));
  await expect(page.getByText("Available")).toBeVisible();
  await page.getByLabel("Phone buyers can call").fill("081 222 3333");
  // The MarketWave design is chosen until the dealer picks another.
  await expect(page.getByRole("radio", { name: /^MarketWave/ })).toBeChecked();
  await page.getByText("Bold", { exact: true }).click();
  await expect(page.getByRole("radio", { name: /^Bold/ })).toBeChecked();
  await page.getByRole("button", { name: "Open my store" }).click();
  await expect(page).toHaveURL(/\/editor\/[0-9a-f-]{36}$/, { timeout: 20_000 });

  // Edit the hero: the preview follows every keystroke.
  const settings = page.getByRole("complementary", { name: "Settings" });
  const preview = page.getByRole("main");
  await page.getByRole("complementary", { name: "Pages and blocks" }).getByRole("button", { name: /^Hero banner/ }).click();
  await settings.getByRole("textbox", { name: /^Heading/ }).fill("Imports you can trust");
  await expect(preview.getByRole("heading", { name: "Imports you can trust" })).toBeVisible();

  // Add a block from the palette; undo and redo it.
  const outline = page.getByRole("list", { name: "Blocks" });
  const before = await outline.getByRole("listitem").count();
  await page.getByRole("button", { name: "Add block" }).click();
  await page.getByRole("dialog").getByRole("button", { name: /Questions & answers/ }).click();
  await expect(outline.getByRole("listitem")).toHaveCount(before + 1);
  await page.getByRole("button", { name: "Undo", exact: true }).click();
  await expect(outline.getByRole("listitem")).toHaveCount(before);
  await page.getByRole("button", { name: "Redo", exact: true }).click();
  await expect(outline.getByRole("listitem")).toHaveCount(before + 1);

  // Theme: with no block selected (undo cleared the selection), the panel shows the site settings.
  await settings.getByLabel("Main colour").fill("#0f766e");
  await expect(page.getByText("Draft saved")).toBeVisible({ timeout: 10_000 });

  // Publish, then visit the dealer's own address.
  await page.getByRole("button", { name: "Publish", exact: true }).click();
  await page.getByRole("dialog").getByLabel(/What changed/).fill("Launch");
  await page.getByRole("dialog").getByRole("button", { name: "Publish now" }).click();
  await expect(page.getByText("Version 1 is live")).toBeVisible();

  await page.goto(`http://${handleOf(name)}.localhost:3000/`);
  await expect(page.getByRole("heading", { level: 1, name: "Imports you can trust" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Questions buyers ask" })).toBeVisible();
  expect(await page.locator("[class*='@container']").first().evaluate((el) => getComputedStyle(el).getPropertyValue("--primary").trim()))
    .toBe("#0f766e");
  await page.getByRole("navigation", { name: "Site" }).getByRole("link", { name: "Our stock" }).click();
  await expect(page).toHaveURL(`http://${handleOf(name)}.localhost:3000/stock`);
});

test("a store's ads appear on its website and link both ways", async ({ page }) => {
  test.setTimeout(120_000);
  await verifiedSeller(page);
  const token = await accessToken(page.request);
  const name = `Kandy Motors ${uniqueWord()}`;
  const { storeId, handle } = await publishedStore(page.request, token, name);
  const word = uniqueWord();
  const ad = await createLiveAd(page.request, token, `Toyota Premio 2018 G superior ${word}`, { storeId });
  await untilSearchable(page.request, `storeId=${storeId}`);

  // Path fallback: same site, links stay under /s/{handle}.
  await page.goto(`/s/${handle}/stock`);
  const card = page.getByRole("link", { name: new RegExp(word) });
  await expect(card).toBeVisible();
  await card.click();
  await expect(page).toHaveURL(new RegExp(`/s/${handle}/vehicles/${ad.slug}$`));
  await expect(page.getByRole("heading", { level: 1, name: new RegExp(word) })).toBeVisible();
  await expect(page.getByText(name, { exact: true }).first()).toBeVisible();

  // The marketplace ad page points to the dealer.
  await page.goto(`/ads/${ad.slug}`);
  await expect(page.getByText("Sold by dealer")).toBeVisible();
  await expect(page.getByRole("link", { name })).toHaveAttribute("href", `http://${handle}.localhost:3000`);
});

test("the dealer directory lists published sites; unknown addresses are not found", async ({ page }) => {
  await verifiedSeller(page);
  const name = `Galle Auto Hub ${uniqueWord()}`;
  await publishedStore(page.request, await accessToken(page.request), name);

  await page.goto(`/dealers?q=${encodeURIComponent(name)}`);
  await expect(page.getByRole("link", { name })).toHaveAttribute("href", `http://${handleOf(name)}.localhost:3000`);

  await page.goto("http://no-such-dealer.localhost:3000/");
  await expect(page.getByRole("heading", { name: "We couldn't find that page" })).toBeVisible();
});

test("a dealer words their sign-in page in the editor, and can switch customer accounts off", async ({ page }) => {
  test.setTimeout(120_000);
  await verifiedSeller(page);
  const name = `Matara Motors ${uniqueWord()}`;
  const { storeId, handle } = await publishedStore(page.request, await accessToken(page.request), name, "marketwave");
  const settings = page.getByRole("complementary", { name: "Settings" });
  const outline = page.getByRole("complementary", { name: "Pages and blocks" });
  const publish = async (note: string, version: number) => {
    await page.getByRole("button", { name: "Publish", exact: true }).click();
    await page.getByRole("dialog").getByLabel(/What changed/).fill(note);
    await page.getByRole("dialog").getByRole("button", { name: "Publish now" }).click();
    await expect(page.getByText(`Version ${version} is live`)).toBeVisible();
  };

  // The sign-in page previews in the site's frame as the dealer types.
  await page.goto(`/editor/${storeId}`);
  await outline.getByRole("button", { name: /^Sign in/ }).click();
  await settings.getByLabel("Headline").fill("Your next import starts here");
  await expect(page.getByRole("main").getByText("Your next import starts here")).toBeVisible();
  await expect(page.getByText("Draft saved")).toBeVisible({ timeout: 10_000 });
  await publish("Sign-in words", 2);

  await page.goto(`http://${handle}.localhost:3000/login`);
  await expect(page.getByText("Your next import starts here")).toBeVisible();

  // Customer accounts off: no sign-in in the header, and the pages are gone.
  await page.goto(`/editor/${storeId}`);
  await outline.getByRole("button", { name: /^Home/ }).click();
  await settings.getByLabel(/^Customer accounts/).uncheck();
  await expect(outline.getByText("Customer accounts are switched off")).toBeVisible();
  await expect(page.getByText("Draft saved")).toBeVisible({ timeout: 10_000 });
  await publish("No accounts", 3);

  await page.goto(`http://${handle}.localhost:3000/`);
  await expect(page.getByRole("banner").getByRole("link", { name: "Sign in" })).toHaveCount(0);
  await page.goto(`http://${handle}.localhost:3000/login`);
  await expect(page.getByRole("heading", { name: "We couldn't find that page" })).toBeVisible();
});
