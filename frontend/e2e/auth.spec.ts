import { expect, test } from "@playwright/test";

// These run without the backend: the session restore fails, so the visitor is anonymous.

test("account pages send anonymous visitors to sign in and remember where they were going", async ({ page }) => {
  await page.goto("/account/security");

  await expect(page).toHaveURL(/\/login\?next=%2Faccount%2Fsecurity$/);
  await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();
});

test("registration validates on the client before calling the API", async ({ page }) => {
  await page.goto("/register");

  await page.getByLabel("Email").fill("not-an-email");
  await page.getByLabel("Password", { exact: true }).fill("password123");
  await page.getByRole("button", { name: "Create account" }).click();

  await expect(page.getByText("Enter your first name")).toBeVisible();
  await expect(page.getByText("Enter a valid email address")).toBeVisible();
  await expect(page.getByText("This password is too common")).toBeVisible();
  await expect(page.getByText("Please accept the terms to continue")).toBeVisible();
});

test("password strength meter reacts as the user types", async ({ page }) => {
  await page.goto("/register");
  const password = page.getByLabel("Password", { exact: true });

  await password.fill("abc12345");
  await expect(page.getByText("Weak")).toBeVisible();
  await password.fill("Colombo-2026-Kandy!");
  // Exact: the dev overlay can show text with "strongly" in it.
  await expect(page.getByText("Strong", { exact: true })).toBeVisible();
});

test("sign-in form shows a friendly message when the API is unreachable", async ({ page }) => {
  await page.goto("/login");

  await page.getByLabel("Email").fill("rajiv@example.com");
  await page.getByLabel("Password", { exact: true }).fill("Colombo2026");
  await page.getByRole("button", { name: "Sign in" }).click();

  // Next.js adds its own role="alert" route announcer, so look for ours by content.
  await expect(page.getByRole("alert").filter({ hasText: /reach MarketWave|incorrect|Too many attempts/ })).toBeVisible();
});
