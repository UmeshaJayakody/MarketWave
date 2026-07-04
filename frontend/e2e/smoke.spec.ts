import { expect, test } from "@playwright/test";

test("home page offers search and categories", async ({ page }) => {
  await page.goto("/");

  await expect(page.getByRole("heading", { level: 1 })).toContainText("Find your next vehicle");
  await expect(page.getByRole("search")).toBeVisible();
  await expect(page.getByRole("link", { name: "Motorcycles" })).toBeVisible();
});

// Dealer sites need the backend: see dealer.spec.ts. Host routing is unit-tested in lib/tenancy.test.ts.
