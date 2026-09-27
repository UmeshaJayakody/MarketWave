import { expect, test } from "@playwright/test";
import { accessToken, backendUp, createLiveAd, uniqueWord, verifiedSeller } from "./support";

/**
 * Wanted requests against the real stack: a buyer posts one from a sentence, a seller's new
 * ad that fits is matched to it (listing -> Kafka -> search -> notification), and another
 * seller offers a vehicle from the board.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "three browsers side by side; one viewport is enough");

test("a buyer posts what they want, a new ad is matched and a seller offers another", async ({ browser }) => {
  test.setTimeout(240_000);
  const [buyerContext, sellerContext, dealerContext] = await Promise.all([browser.newContext(), browser.newContext(), browser.newContext()]);
  const buyer = await buyerContext.newPage();
  const seller = await sellerContext.newPage();
  const dealer = await dealerContext.newPage();
  const word = uniqueWord();

  // The buyer describes the vehicle in a sentence; the form fills itself in.
  await verifiedSeller(buyer, { firstName: "Nimal" });
  await buyer.goto("/wanted/new");
  await buyer.getByLabel("What are you looking for?").fill("hybrid hatchback under 8 million near kandy");
  await buyer.getByRole("button", { name: "Fill in" }).click();
  const understood = buyer.getByRole("list", { name: "Understood" });
  await expect(understood.getByRole("button", { name: "Remove: Hatchback" })).toBeVisible({ timeout: 30_000 });
  await expect(understood.getByRole("button", { name: /Remove: Near Kandy/ })).toBeVisible();
  await expect(buyer.getByLabel("Budget (LKR, optional)")).toHaveValue("8000000");
  await buyer.getByLabel("Title").fill(`Hybrid hatchback for my commute ${word}`);
  await buyer.getByRole("button", { name: "Post wanted request" }).click();
  await expect(buyer).toHaveURL(/\/wanted\/(?!new$)[\w-]+$/, { timeout: 20_000 });
  const requestUrl = buyer.url();
  await expect(buyer.getByText("Nothing yet.")).toBeVisible();

  // It is on the public board.
  await dealer.goto("/wanted");
  await expect(dealer.getByRole("link", { name: new RegExp(`commute ${word}`) })).toBeVisible({ timeout: 20_000 });

  // A seller lists a hybrid hatchback in Kandy at Rs 7,250,000: the buyer hears about it.
  await verifiedSeller(seller, { firstName: "Kamal" });
  const matching = await createLiveAd(seller.request, await accessToken(seller.request), `Toyota Aqua ${word}`);
  await expect(buyer.getByText(/A match for your wanted request/).first()).toBeVisible({ timeout: 30_000 });
  const matches = buyer.getByRole("list", { name: "Matches" });
  await expect(matches.getByRole("link", { name: new RegExp(`Toyota Aqua ${word}`) })).toBeVisible({ timeout: 15_000 });

  // A dealer with a dearer car offers it anyway, with a note.
  await verifiedSeller(dealer, { firstName: "Sunil" });
  const offered = await createLiveAd(dealer.request, await accessToken(dealer.request), `Honda Fit ${word}`, { price: 9_400_000 });
  await dealer.goto(requestUrl);
  await dealer.getByRole("button", { name: "Offer a vehicle" }).click();
  const dialog = dealer.getByRole("dialog");
  await dialog.locator("label", { has: dealer.getByRole("radio", { name: new RegExp(`Honda Fit ${word}`) }) }).click({ timeout: 20_000 });
  await dialog.getByLabel("Message (optional)").fill("A little over budget, but one owner");
  await dialog.getByRole("button", { name: "Send offer" }).click();
  await expect(dealer.getByText("Offer sent.")).toBeVisible();

  await expect(buyer.getByText(/A seller offered you Honda Fit/).first()).toBeVisible({ timeout: 30_000 });
  await expect(matches.getByRole("link", { name: new RegExp(`Honda Fit ${word}`) })).toContainText("A little over budget");

  // The buyer closes the request; it leaves the board.
  await buyer.getByRole("button", { name: "Close request" }).click();
  await buyer.getByRole("dialog").getByRole("button", { name: "Close request" }).click();
  await expect(buyer.getByText("Closed", { exact: true })).toBeVisible();
  await dealer.goto("/wanted");
  await expect(dealer.getByRole("heading", { name: "Wanted" })).toBeVisible();
  await expect(dealer.getByRole("link", { name: new RegExp(`commute ${word}`) })).toHaveCount(0);

  expect(matching.slug).toBeTruthy();
  expect(offered.slug).toBeTruthy();
  await Promise.all([buyerContext.close(), sellerContext.close(), dealerContext.close()]);
});
