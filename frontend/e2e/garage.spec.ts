import { expect, test } from "@playwright/test";
import { accessToken, backendUp, createLiveAd, uniqueWord, verifiedSeller } from "./support";

/**
 * Price insights against the real stack: My Garage asks listing-service, which asks
 * search-service over a load-balanced HTTP interface; ad pages show how the price compares.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test("an owner sees what their car is worth, and ad pages compare prices", async ({ page }) => {
  test.setTimeout(180_000);
  await verifiedSeller(page, { firstName: "Nimal" });

  // Enough comparables: three live Toyota Aquas (the e2e ads) at Rs 7,250,000.
  const token = await accessToken(page.request);
  const ads: { id: string; slug: string }[] = [];
  for (let i = 0; i < 3; i++) ads.push(await createLiveAd(page.request, token, `Toyota Aqua ${uniqueWord()}`));

  await page.goto("/account/garage");
  await page.getByRole("button", { name: "Add a vehicle" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Make").selectOption({ label: "Toyota" });
  await dialog.getByLabel("Model").selectOption({ label: "Aqua" });
  await dialog.getByLabel("Year").fill("2018");
  await dialog.getByLabel("Mileage (km)").fill("48000");
  await dialog.getByLabel("Name (optional)").fill("The family car");
  await dialog.getByRole("button", { name: "Add to My Garage" }).click();

  const vehicles = page.getByRole("list", { name: "My vehicles" });
  await expect(vehicles.getByText("The family car")).toBeVisible({ timeout: 20_000 });
  await expect(vehicles.getByText("Worth about")).toBeVisible();
  await expect(vehicles.getByText(/Based on \d+ Toyota Aqua ads/)).toBeVisible();

  // The ad page compares its asking price with similar ads (after search has indexed them).
  await expect.poll(async () => {
    await page.goto(`/ads/${ads[0].slug}`);
    return page.getByText(/price for similar ads|below similar ads|above similar ads/).count();
  }, { timeout: 60_000, intervals: [3_000] }).toBeGreaterThan(0);

  await page.goto("/account/garage");
  await vehicles.getByRole("button", { name: "Remove Toyota Aqua" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Remove" }).click();
  await expect(page.getByText("Nothing in your garage yet")).toBeVisible();
});
