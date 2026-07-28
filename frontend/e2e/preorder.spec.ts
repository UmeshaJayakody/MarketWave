import { expect, test } from "@playwright/test";
import { API, accessToken, backendUp, createLiveAd, uniqueWord, verifiedSeller } from "./support";

/**
 * Reservations against the real stack: the seller opens them for a live ad, a buyer reserves,
 * the seller works it through and both sides write notes; each hears about the other's moves.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "two browsers side by side; one viewport is enough");

test("a buyer reserves a vehicle and the seller works it through", async ({ browser }) => {
  test.setTimeout(180_000);
  const [sellerContext, buyerContext] = await Promise.all([browser.newContext(), browser.newContext()]);
  const seller = await sellerContext.newPage();
  const buyer = await buyerContext.newPage();

  // A live ad; commerce-service learns about it from Kafka, so wait until it has.
  await verifiedSeller(seller, { firstName: "Kamal" });
  const title = `Toyota Raize ${uniqueWord()}`;
  const token = await accessToken(seller.request);
  const ad = await createLiveAd(seller.request, token, title);
  await expect.poll(async () => (await seller.request.put(`${API}/api/v1/preorders/settings/${ad.id}`, {
    headers: { Authorization: `Bearer ${token}` }, data: { enabled: false },
  })).status(), { timeout: 20_000 }).toBe(200);

  // The seller opens reservations from My ads.
  await seller.goto("/seller/ads");
  await seller.getByRole("listitem").filter({ hasText: title }).getByRole("button", { name: "Reservations" }).click();
  const settings = seller.getByRole("dialog");
  await settings.getByRole("switch", { name: "Take reservations for this vehicle" }).check();
  await settings.getByLabel(/^Note for buyers/).fill("Arriving next month");
  await settings.getByRole("button", { name: "Save" }).click();
  await expect(seller.getByText("Buyers can now reserve this vehicle")).toBeVisible();

  // A buyer reserves from the ad page, with an offer.
  await verifiedSeller(buyer, { firstName: "Nimal" });
  await buyer.goto(`/ads/${ad.slug}`);
  const panel = buyer.getByRole("region", { name: "Reservations" });
  await expect(panel.getByText("Arriving next month")).toBeVisible({ timeout: 20_000 });
  await panel.getByRole("button", { name: "Reserve this vehicle" }).click();
  const reserve = buyer.getByRole("dialog");
  await expect(reserve.getByLabel("Your phone number")).toHaveValue("077 123 4567");
  await reserve.getByLabel(/^Your offer/).fill("6900000");
  await reserve.getByLabel(/^Message/).fill("Can I see it on Saturday?");
  await reserve.getByRole("button", { name: "Send reservation" }).click();
  await expect(buyer).toHaveURL(/\/preorders\/[\w-]+$/, { timeout: 20_000 });
  await expect(buyer.getByText("Waiting for the seller to get in touch.")).toBeVisible();

  // The seller is told, finds it in their reservations, and calls back.
  await expect(seller.getByText(`New reservation: ${title}`).first()).toBeVisible({ timeout: 20_000 });
  await seller.goto("/seller/preorders");
  await seller.getByRole("link", { name: new RegExp(title) }).click();
  await expect(seller.getByText("Rs 6,900,000")).toBeVisible();
  await expect(seller.getByText("Can I see it on Saturday?")).toBeVisible();
  await seller.getByRole("button", { name: "Mark as contacted" }).click();
  await expect(seller.getByText("Accept to hold the vehicle for them, or decline.")).toBeVisible();

  // A note each way, then the seller accepts; the buyer's page catches up without a reload.
  const notes = seller.getByRole("region", { name: "Notes" });
  await notes.getByLabel("Write a note").fill("Saturday at 10 works, see you at the showroom");
  await notes.getByRole("button", { name: "Send" }).click();
  await expect(notes.getByText("Saturday at 10 works")).toBeVisible();
  await seller.getByRole("button", { name: "Accept" }).click();
  await expect(seller.getByText("You're holding this vehicle for them.")).toBeVisible();

  await expect(buyer.getByText("The seller is holding this vehicle for you.")).toBeVisible({ timeout: 25_000 });
  await expect(buyer.getByRole("list", { name: "Notes" }).getByText("Saturday at 10 works")).toBeVisible();

  // The buyer changes their mind; once it is closed they could reserve again.
  await buyer.getByRole("button", { name: "Cancel reservation" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Cancel reservation" }).click();
  await expect(buyer.getByText("You cancelled this reservation.")).toBeVisible();
  await expect(buyer.getByRole("region", { name: "Notes" }).getByText("This reservation is closed.")).toBeVisible();
  await buyer.goto(`/ads/${ad.slug}`);
  await expect(panel.getByRole("button", { name: "Reserve this vehicle" })).toBeVisible({ timeout: 20_000 });

  await Promise.all([sellerContext.close(), buyerContext.close()]);
});
