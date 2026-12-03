import { expect, test } from "@playwright/test";
import { backendUp, verifiedSeller } from "./support";

/**
 * Ask MarketWave from the header: anyone can ask and gets an answer, written by the model or,
 * without one, from the search and the help (so this doesn't depend on a model running).
 * Signed in, the chat is kept: it's listed under past chats, opens again, and can be deleted.
 */

test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "one viewport is enough for the journey");

/** A CPU model can take a minute; the offline answer comes at once. */
const ANSWER_TIMEOUT = 150_000;

test("anyone can ask and gets an answer", async ({ page }) => {
  test.setTimeout(200_000);
  await page.goto("/vehicles");
  await page.getByRole("button", { name: "Ask MarketWave", exact: true }).click();

  const panel = page.getByRole("dialog", { name: "Ask MarketWave" });
  await expect(panel.getByText("What are you looking for?")).toBeVisible();
  await expect(panel.getByRole("button", { name: "How do free ads and ad slots work?" })).toBeVisible();

  await panel.getByLabel("Your question").fill("How do free ads and ad slots work?");
  await panel.getByLabel("Your question").press("Enter");

  // The chat's own messages (answers have lists and cards inside them).
  const messages = panel.getByRole("list", { name: "Chat" }).locator(":scope > li");
  await expect(messages.first()).toContainText("How do free ads and ad slots work?");
  // Finished when Send is back in place of Stop.
  await expect(panel.getByRole("button", { name: "Send" })).toBeVisible({ timeout: ANSWER_TIMEOUT });
  const answer = messages.nth(1);
  await expect(answer).not.toBeEmpty();
  await expect(answer).not.toContainText("couldn't be reached");

  // The chat stays as it was across pages.
  await panel.getByRole("button", { name: "Close" }).click();
  await page.goto("/dealers");
  await page.getByRole("button", { name: "Ask MarketWave", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Ask MarketWave" }).getByRole("list", { name: "Chat" }).locator(":scope > li"))
    .toHaveCount(2);

  // A new chat starts empty.
  await page.getByRole("button", { name: "New chat" }).click();
  await expect(page.getByText("What are you looking for?")).toBeVisible();
});

test("a signed-in visitor's chats are kept", async ({ page }) => {
  test.setTimeout(240_000);
  await verifiedSeller(page);
  await page.goto("/");
  await page.getByRole("button", { name: "Ask MarketWave", exact: true }).click();
  const panel = page.getByRole("dialog", { name: "Ask MarketWave" });
  await expect(panel.getByText(/^Hi .+, what are you looking for\?$/)).toBeVisible();

  await panel.getByRole("button", { name: "How are my ads doing?" }).click();
  await expect(panel.getByRole("button", { name: "Send" })).toBeVisible({ timeout: ANSWER_TIMEOUT });

  await panel.getByRole("button", { name: "Past chats" }).click();
  const past = panel.getByRole("list", { name: "Past chats" });
  await expect(past.getByRole("listitem")).toHaveCount(1);
  await expect(past).toContainText("How are my ads doing?");

  // Opened again from the list, then deleted.
  await past.getByRole("button", { name: /^How are my ads doing\?/ }).click();
  await expect(panel.getByRole("list", { name: "Chat" }).locator(":scope > li")).toHaveCount(2);
  await panel.getByRole("button", { name: "Past chats" }).click();
  await past.getByRole("button", { name: 'Delete "How are my ads doing?"' }).click();
  await expect(panel.getByText("No past chats yet.")).toBeVisible();
});
