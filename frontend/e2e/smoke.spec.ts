import { expect, test } from "@playwright/test";

test("home page offers search and categories", async ({ page }) => {
  await page.goto("/");

  await expect(page.getByRole("heading", { level: 1 })).toContainText("Compare.");
  await expect(page.getByRole("search")).toBeVisible();
  await expect(page.getByRole("link", { name: "Motorcycles" })).toBeVisible();
});

test("the header floats over the home hero only, and only at the top", async ({ page, isMobile }) => {
  test.skip(isMobile, "the section links are in the menu on phones");
  const header = page.locator("[data-site-header]");
  const floating = () => header.evaluate((element) => getComputedStyle(element).backgroundImage.startsWith("linear-gradient"));

  await page.goto("/");
  await expect.poll(floating).toBe(true);
  await page.mouse.wheel(0, 600);
  await expect.poll(floating).toBe(false);
  await page.evaluate(() => window.scrollTo(0, 0));
  await expect.poll(floating).toBe(true);

  // Another page, reached from home: the home page stays in the document, hidden, and must not count.
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "Vehicles" }).click();
  await expect(page).toHaveURL(/\/vehicles/);
  await expect.poll(floating).toBe(false);
});

// Dealer sites need the backend: see dealer.spec.ts. Host routing is unit-tested in lib/tenancy.test.ts.
