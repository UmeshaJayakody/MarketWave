import { expect, test } from "@playwright/test";
import { accessToken, backendUp, createLiveAd, uniqueWord, verifiedSeller } from "./support";

/**
 * Auctions against the real stack: the seller starts one from My ads, two bidders watch the
 * ad page, and each bid reaches the other live (commerce-service -> Kafka -> WebSocket hub).
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "three browsers side by side; one viewport is enough");

test("bidders outbid each other live on the ad page", async ({ browser }) => {
  test.setTimeout(180_000);
  const [sellerContext, nimalContext, sunilContext] = await Promise.all([browser.newContext(), browser.newContext(), browser.newContext()]);
  const seller = await sellerContext.newPage();
  const nimal = await nimalContext.newPage();
  const sunil = await sunilContext.newPage();

  // The seller auctions a live ad from My ads.
  await verifiedSeller(seller, { firstName: "Kamal" });
  const title = `Honda Vezel Z ${uniqueWord()}`;
  const ad = await createLiveAd(seller.request, await accessToken(seller.request), title);
  await seller.goto("/seller/ads");
  await seller.getByRole("listitem").filter({ hasText: title }).getByRole("button", { name: "Auction" }).click();
  const dialog = seller.getByRole("dialog");
  await dialog.getByLabel(/^Starting bid/).fill("5000000");
  await dialog.getByLabel(/^Smallest raise/).fill("50000");
  await dialog.getByLabel("Runs for").selectOption({ label: "1 hour" });
  await dialog.getByRole("button", { name: "Start the auction" }).click();
  await expect(seller.getByText("Your auction is live")).toBeVisible();

  // Two bidders watch the ad.
  await verifiedSeller(nimal, { firstName: "Nimal" });
  await verifiedSeller(sunil, { firstName: "Sunil" });
  await nimal.goto(`/ads/${ad.slug}`);
  await sunil.goto(`/ads/${ad.slug}`);
  const nimalPanel = nimal.getByRole("region", { name: "Auction" });
  const sunilPanel = sunil.getByRole("region", { name: "Auction" });
  await expect(nimalPanel.getByText("Starting bid")).toBeVisible({ timeout: 20_000 });
  await expect(sunilPanel.getByText("No reserve")).toBeVisible();

  // Nimal opens the bidding; Sunil sees it without reloading.
  await nimalPanel.getByRole("button", { name: "Place bid" }).click();
  await expect(nimalPanel.getByText("You're the highest bidder")).toBeVisible();
  await expect(sunilPanel.getByText("1 bid ·")).toBeVisible({ timeout: 15_000 });
  await expect(sunilPanel.getByLabel(/^Your bid/)).toHaveValue("5050000");

  // Sunil outbids; Nimal's panel updates live and they are told.
  await sunilPanel.getByRole("button", { name: "Place bid" }).click();
  await expect(sunilPanel.getByText("You're the highest bidder")).toBeVisible();
  await expect(nimalPanel.getByText("2 bids ·")).toBeVisible({ timeout: 15_000 });
  await expect(nimalPanel.getByText("You're the highest bidder")).toBeHidden();
  await expect(nimal.getByText(`You've been outbid on ${title}`).first()).toBeVisible({ timeout: 20_000 });

  // The form follows the new minimum, and will not send a bid below it.
  const nimalBid = nimalPanel.getByLabel(/^Your bid/);
  await expect(nimalBid).toHaveValue("5100000");
  await nimalBid.fill("5060000");
  expect(await nimalBid.evaluate((input: HTMLInputElement) => input.validity.rangeUnderflow)).toBe(true);

  // And it is listed among the auctions running now.
  await nimal.goto("/auctions");
  await expect(nimal.getByRole("link", { name: new RegExp(title) })).toBeVisible();

  await Promise.all([sellerContext.close(), nimalContext.close(), sunilContext.close()]);
});
