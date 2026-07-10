import { expect, test } from "@playwright/test";
import { accessToken, backendUp, createLiveAd, MAILPIT, uniqueWord, verifiedSeller } from "./support";

/**
 * Chat and notifications against the real stack: messages go over HTTP, and arrive on the
 * other side over the WebSocket hub (gateway -> chat-service -> Redis fan-out); ad approvals
 * reach the seller's bell through notification-service and the same hub.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "two browsers side by side; one viewport is enough");

test("a buyer asks about an ad and the seller answers, live on both sides", async ({ browser }) => {
  test.setTimeout(120_000);
  const sellerContext = await browser.newContext();
  const buyerContext = await browser.newContext();
  const seller = await sellerContext.newPage();
  const buyer = await buyerContext.newPage();

  await verifiedSeller(seller, { firstName: "Kamal" });
  const word = uniqueWord();
  const ad = await createLiveAd(seller.request, await accessToken(seller.request), `Toyota Aqua 2017 G ${word}`);
  await seller.goto("/messages");
  await expect(seller.getByText("Pick a conversation to read it.")).toBeVisible();

  // The buyer asks from the ad page.
  await verifiedSeller(buyer, { firstName: "Nimal" });
  await buyer.goto(`/ads/${ad.slug}`);
  await buyer.getByRole("button", { name: "Chat with seller" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Is the price negotiable?" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Send message" }).click();
  await expect(buyer).toHaveURL(/\/messages\/[0-9a-f-]{36}$/, { timeout: 20_000 });
  const buyerThread = buyer.getByRole("log", { name: "Messages" });
  await expect(buyerThread.getByText("Is the price negotiable?")).toBeVisible();

  // The seller's inbox and badge update without a reload.
  await expect(seller.getByRole("link", { name: "Messages, 1 unread" })).toBeVisible({ timeout: 15_000 });
  const conversation = seller.getByRole("navigation", { name: "Conversations" }).getByRole("link", { name: /Nimal/ });
  await expect(conversation).toContainText(word);
  await conversation.click();
  const sellerThread = seller.getByRole("log", { name: "Messages" });
  await expect(sellerThread.getByText("Is the price negotiable?")).toBeVisible();

  // Opening it marks it read: the buyer sees "Seen".
  await expect(buyerThread.getByText("Seen")).toBeVisible({ timeout: 15_000 });
  await expect(seller.getByRole("link", { name: "Messages", exact: true })).toBeVisible();

  // The seller types (the buyer sees it) and replies (the buyer gets it live).
  const composer = seller.getByRole("textbox", { name: "Message" });
  await composer.pressSequentially("Yes, a little", { delay: 30 });
  await expect(buyerThread.getByLabel("Kamal is typing")).toBeVisible({ timeout: 10_000 });
  await composer.press("Enter");
  await expect(buyerThread.getByText("Yes, a little")).toBeVisible({ timeout: 15_000 });

  // Continuing from the ad page lands in the same conversation.
  await buyer.goto(`/ads/${ad.slug}`);
  await buyer.getByRole("link", { name: "Continue chat" }).click();
  await expect(buyerThread.getByText("Yes, a little")).toBeVisible();

  await sellerContext.close();
  await buyerContext.close();
});

test("a seller hears about their approved ad in the bell and by email", async ({ page }) => {
  test.setTimeout(120_000);
  const { email } = await verifiedSeller(page, { firstName: "Sunil" });
  await page.goto("/");
  const bell = page.getByRole("button", { name: /^Notifications/ });
  await expect(bell).toBeVisible();

  const title = `Honda Vezel RS ${uniqueWord()}`;
  await createLiveAd(page.request, await accessToken(page.request), title);

  // Pushed to the open page: the badge counts it, and the bell lists it.
  await expect(bell).toHaveAccessibleName(/Notifications, \d+ unread/, { timeout: 30_000 });
  await bell.click();
  await expect(page.getByRole("menuitem", { name: new RegExp(`Your ad is live: ${title}`) })).toBeVisible();
  await page.getByRole("menuitem", { name: new RegExp(`Your ad is live: ${title}`) }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();

  // The email goes out on the sender's next run (every 30 seconds).
  await expect
    .poll(async () => (await (await page.request.get(`${MAILPIT}/api/v1/search?query=${encodeURIComponent(`to:${email} subject:"Your ad is live"`)}`)).json()).messages_count,
      { timeout: 60_000, intervals: [2_000] })
    .toBe(1);
});
