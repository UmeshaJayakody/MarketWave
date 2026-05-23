import { expect, test } from "@playwright/test";

test("home page offers search and categories", async ({ page }) => {
  await page.goto("/");

  await expect(page.getByRole("heading", { level: 1 })).toContainText("Find your next vehicle");
  await expect(page.getByRole("search")).toBeVisible();
  await expect(page.getByRole("link", { name: "Motorcycles" })).toBeVisible();
});

test("dealer subdomain renders the dealer site, not the marketplace", async ({ page }) => {
  await page.goto("http://toyotalanka.localhost:3000/");

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("toyotalanka");
  await expect(page.getByRole("link", { name: "Post an ad" })).toHaveCount(0);
});

test("path fallback /s/{handle} renders the same dealer site", async ({ page }) => {
  await page.goto("/s/toyotalanka/stock");

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("toyotalanka");
  await expect(page.getByText("Page: /stock")).toBeVisible();
});
