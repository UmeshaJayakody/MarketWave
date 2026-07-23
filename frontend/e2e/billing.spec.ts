import { expect, test } from "@playwright/test";
import { accessToken, API, backendUp, submittedAd, uniqueWord, verifiedSeller } from "./support";

/**
 * Ad slots against the real stack: the "post an ad" saga between listing-service and
 * commerce-service, and buying slots through the mock gateway (which reports back exactly as
 * PayHere would, through the same signed notification).
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "one viewport is enough for the payment journey");

test("free ads first; then the seller buys slots and the waiting ad goes to review", async ({ page }) => {
  test.setTimeout(180_000);
  await verifiedSeller(page);
  const token = await accessToken(page.request);
  const word = uniqueWord();

  // Three free car ads a month in Sri Lanka; the fourth waits for a paid slot.
  const pending: string[] = [];
  for (let i = 1; i <= 3; i++) {
    const ad = await submittedAd(page.request, token, `Toyota Axio ${i} ${word}`);
    expect(ad.status).toBe("PENDING_REVIEW");
    pending.push(ad.id);
  }
  const waiting = await submittedAd(page.request, token, `Toyota Premio ${word}`);
  expect(waiting.status).toBe("PAYMENT_REQUIRED");

  // The seller sees it among their ads, with a way to pay.
  await page.goto("/seller/ads");
  const row = page.getByRole("listitem").filter({ hasText: `Toyota Premio ${word}` });
  await expect(row.getByText("Needs a slot")).toBeVisible();
  await row.getByRole("link", { name: "Buy a slot" }).click();

  // Billing opens on the car category, with the pack picker ready.
  await expect(page).toHaveURL(/\/seller\/billing\?category=1&ad=/);
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByText("Ad slots for cars")).toBeVisible({ timeout: 15_000 });
  await dialog.getByText("5 slots").click();
  await expect(dialog.getByText("Save 10%")).toBeVisible();
  await dialog.getByRole("button", { name: "Continue to payment" }).click();

  // The test checkout (MOCK gateway); paying sends a PayHere-style signed notification.
  await expect(page).toHaveURL(/\/billing\/checkout\/mock\?payment=/, { timeout: 20_000 });
  await expect(page.getByText("Test checkout: no money moves")).toBeVisible();
  await page.getByRole("button", { name: /^Pay Rs/ }).click();
  await expect(page.getByRole("heading", { name: "Payment received" })).toBeVisible({ timeout: 20_000 });

  // One of the five slots went straight to the waiting ad.
  await page.getByRole("link", { name: "Go to my ads" }).click();
  await expect(page.getByRole("listitem").filter({ hasText: `Toyota Premio ${word}` }).getByText("In review"))
    .toBeVisible({ timeout: 20_000 });
  await page.goto("/seller/billing");
  const cars = page.getByRole("row", { name: /^Cars/ });
  await expect(cars.getByRole("cell").nth(1)).toHaveText("4");
  await expect(page.getByText("Paid", { exact: true })).toBeVisible();

  // Leave the moderation queue as we found it.
  for (const id of [...pending, waiting.id]) {
    await page.request.delete(`${API}/api/v1/ads/${id}`, { headers: { Authorization: `Bearer ${token}` } });
  }
});

test("a declined card leaves nothing charged", async ({ page }) => {
  test.setTimeout(120_000);
  await verifiedSeller(page);
  await page.goto("/seller/billing?category=8");
  const buses = page.getByRole("row", { name: /^Buses/ });
  await buses.getByRole("button", { name: "Buy slots" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Continue to payment" }).click();
  await expect(page).toHaveURL(/\/billing\/checkout\/mock/, { timeout: 20_000 });
  await page.getByRole("button", { name: "Decline the card" }).click();
  await expect(page.getByRole("heading", { name: "Payment didn't go through" })).toBeVisible({ timeout: 20_000 });
  await expect(page.getByText(/^Test card declined/)).toBeVisible();
});
