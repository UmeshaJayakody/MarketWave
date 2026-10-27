import { expect, test } from "@playwright/test";
import { API, accessToken, backendUp, createLiveAd, uniqueWord, untilSearchable, verifiedSeller } from "./support";

/**
 * Pre-orders against the real stack: a dealer lists a vehicle on its way with two places,
 * buyers fill them, and the dealer moves a buyer through the stages and writes to everyone;
 * the buyer follows it all from their account.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "several browsers side by side; one viewport is enough");

/** "2027-03": next month, when the vehicle should arrive. */
function nextMonth(): string {
  const date = new Date();
  date.setUTCDate(1);
  date.setUTCMonth(date.getUTCMonth() + 1);
  return date.toISOString().slice(0, 7);
}

test("a dealer's pre-order fills up and the dealer moves a buyer through the stages", async ({ browser }) => {
  test.setTimeout(240_000);
  const [dealerContext, buyerContext, otherContext, visitorContext] = await Promise.all(
    [browser.newContext(), browser.newContext(), browser.newContext(), browser.newContext()]);
  const dealer = await dealerContext.newPage();
  const buyer = await buyerContext.newPage();
  const other = await otherContext.newPage();
  const visitor = await visitorContext.newPage();
  const word = uniqueWord();
  const title = `BYD Atto 3 ${word}`;

  // A dealer with a store lists a vehicle that's on its way.
  await verifiedSeller(dealer, { firstName: "Kamal" });
  const token = await accessToken(dealer.request);
  const auth = { Authorization: `Bearer ${token}` };
  const store = await (await dealer.request.post(`${API}/api/v1/stores`, {
    headers: auth, data: { name: `Lanka EV ${word}`, handle: `lanka-ev-${word}`, city: "Colombo", phone: "011 222 3333" },
  })).json();
  const ad = await createLiveAd(dealer.request, token, title, {
    storeId: store.store.id, availability: "PRE_ORDER", expectedArrival: nextMonth(), originCountry: "CN", condition: "BRAND_NEW",
    mileageKm: 0,
  });
  await expect.poll(async () => (await (await dealer.request.get(`${API}/api/v1/preorders/ads/${ad.id}`)).json()).preOrder,
    { timeout: 30_000 }).toBe(true);

  // The dealer sets two places from the pre-orders page.
  await dealer.goto("/seller/preorders");
  await dealer.getByRole("listitem").filter({ hasText: title }).getByRole("link", { name: "Manage" }).click();
  await dealer.getByLabel("Places", { exact: true }).fill("2");
  await dealer.getByRole("button", { name: "Save settings" }).click();
  await expect(dealer.getByText("Pre-order settings saved")).toBeVisible();

  // It shows as a pre-order in search, with its places.
  await untilSearchable(dealer.request, `availability=pre-order&q=${word}`);
  // Its own search: a shared one may be cached from before this ad existed.
  await visitor.goto(`/vehicles?availability=pre-order&q=${word}`);
  const card = visitor.getByRole("article").filter({ hasText: title });
  await expect(card.getByText("Pre-order", { exact: true })).toBeVisible({ timeout: 20_000 });

  // A buyer registers from the ad page and lands on their pre-order.
  await verifiedSeller(buyer, { firstName: "Nimal" });
  await buyer.goto(`/ads/${ad.slug}`);
  const panel = buyer.getByRole("region", { name: "Pre-order" });
  await expect(panel.getByText("0 of 2 places taken")).toBeVisible({ timeout: 20_000 });
  await panel.getByRole("button", { name: "Pre-order this vehicle" }).click();
  await buyer.getByRole("dialog").getByLabel("Your phone number").fill("077 123 4567");
  await buyer.getByRole("dialog").getByRole("button", { name: "Register" }).click();
  await expect(buyer).toHaveURL(/\/preorders\/[\w-]+$/, { timeout: 20_000 });
  await expect(buyer.getByRole("list", { name: "Progress" }).getByRole("listitem").first()).toContainText("Registered");

  // A second buyer takes the last place: registration closes, and the ad says so.
  await verifiedSeller(other, { firstName: "Shanika" });
  const registered = await other.request.post(`${API}/api/v1/preorders`, {
    headers: { Authorization: `Bearer ${await accessToken(other.request)}`, "Idempotency-Key": `e2e-${word}-other` },
    data: { adId: ad.id, phone: "077 765 4321" },
  });
  expect(registered.status()).toBe(201);
  await visitor.goto(`/ads/${ad.slug}`);
  await expect(visitor.getByRole("region", { name: "Pre-order" }).getByText("All places are taken.")).toBeVisible({ timeout: 20_000 });

  // The dealer moves Nimal on with a note, and writes to everyone waiting.
  await dealer.reload();
  const people = dealer.getByRole("list", { name: "People registered" });
  await expect(people.getByRole("listitem")).toHaveCount(2, { timeout: 20_000 });
  await people.getByRole("checkbox", { name: /Select Nimal/ }).check();
  await dealer.getByLabel("Move 1 to").selectOption({ label: "Shipping" });
  await dealer.getByLabel("Note (optional)").fill("Left Shanghai on Monday");
  await dealer.getByRole("button", { name: "Move", exact: true }).click();
  await expect(dealer.getByText(/Moved 1 person/)).toBeVisible();
  await dealer.getByRole("button", { name: "Message everyone waiting" }).click();
  await dealer.getByRole("dialog").getByLabel("Message").fill("The ship is two days early");
  await dealer.getByRole("dialog").getByRole("button", { name: "Send" }).click();
  await expect(dealer.getByText("Sent to 2 people")).toBeVisible();

  // Nimal sees the stage, the note and the message.
  await buyer.reload();
  const shipping = buyer.getByRole("list", { name: "Progress" }).getByRole("listitem").filter({ hasText: "Shipping" });
  await expect(shipping).toContainText("Now", { timeout: 20_000 });
  await expect(shipping).toContainText("Left Shanghai on Monday");
  await expect(buyer.getByRole("list", { name: "Messages" })).toContainText("The ship is two days early");

  // Nimal cancels; a place is free again.
  await buyer.getByRole("button", { name: "Cancel my pre-order" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Bought one elsewhere" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Cancel pre-order" }).click();
  await expect(buyer.getByText("Your pre-order is cancelled")).toBeVisible();
  await visitor.reload();
  await expect(visitor.getByRole("region", { name: "Pre-order" }).getByText("1 of 2 places taken")).toBeVisible({ timeout: 20_000 });

  await Promise.all([dealerContext.close(), buyerContext.close(), otherContext.close(), visitorContext.close()]);
});
