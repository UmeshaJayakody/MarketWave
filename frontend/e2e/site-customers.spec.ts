import { expect, test, type APIRequestContext } from "@playwright/test";
import { API, MAILPIT, accessToken, backendUp, createLiveAd, uniqueWord, verifiedSeller } from "./support";

/**
 * A dealer's own customers, against the real stack: they sign up on the dealer's site, confirm
 * their email there, pre-order, save and message without ever leaving it, and the dealer
 * answers from MarketWave. Their account is the site's own: it doesn't open MarketWave.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "two browsers side by side; one viewport is enough");

/** "2027-03": next month, when the vehicle should arrive. */
function nextMonth(): string {
  const date = new Date();
  date.setUTCDate(1);
  date.setUTCMonth(date.getUTCMonth() + 1);
  return date.toISOString().slice(0, 7);
}

/** The confirmation link in the newest email to this address, and who it says it's from. */
async function confirmationEmail(request: APIRequestContext, email: string) {
  await expect.poll(async () => (await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json()).messages_count,
    { timeout: 15_000 }).toBeGreaterThan(0);
  const { messages } = await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json();
  const message = await (await request.get(`${MAILPIT}/api/v1/message/${messages[0].ID}`)).json();
  return { link: /https?:\/\/\S+\/verify-email\?token=[\w-]+/.exec(message.Text)?.[0] ?? "", from: message.From.Name as string };
}

test("a dealer's customer signs up on the dealer's site and does everything there", async ({ browser }) => {
  test.setTimeout(240_000);
  const [dealerContext, siteContext] = await Promise.all([browser.newContext(), browser.newContext()]);
  const dealer = await dealerContext.newPage();
  const site = await siteContext.newPage();
  const word = uniqueWord();
  const handle = `kia-house-${word}`;
  const address = `http://${handle}.localhost:3000`;
  const storeName = `Kia House ${word}`;

  // A dealer with a published site lists a vehicle that's on its way.
  await verifiedSeller(dealer, { firstName: "Ruwan" });
  const token = await accessToken(dealer.request);
  const auth = { Authorization: `Bearer ${token}` };
  const store = await (await dealer.request.post(`${API}/api/v1/stores`, {
    headers: auth, data: { name: storeName, handle, city: "Galle", phone: "091 222 3333" },
  })).json();
  expect((await dealer.request.post(`${API}/api/v1/stores/${store.store.id}/site/publish`, { headers: auth, data: {} })).ok()).toBe(true);
  const ad = await createLiveAd(dealer.request, token, `Kia EV6 ${word}`, {
    storeId: store.store.id, availability: "PRE_ORDER", expectedArrival: nextMonth(), originCountry: "KR", condition: "BRAND_NEW",
    mileageKm: 0,
  });
  await expect.poll(async () => (await (await dealer.request.get(`${API}/api/v1/preorders/ads/${ad.id}`)).json()).preOrder,
    { timeout: 30_000 }).toBe(true);

  // A visitor signs up on the dealer's site, in the dealer's frame.
  const email = `dilani-${word}@example.com`;
  await site.goto(`${address}/vehicles/${ad.slug}`);
  await site.getByRole("banner").getByRole("link", { name: "Sign in" }).click();
  await expect(site).toHaveURL(`${address}/login`);
  await site.getByRole("link", { name: "Create an account" }).click();
  await site.getByLabel("First name").fill("Dilani");
  await site.getByLabel("Email").fill(email);
  await site.getByLabel("Password", { exact: true }).fill("Kandy-Lake-2026");
  await site.getByLabel("Phone (optional)").fill("077 555 1212");
  await expect(site.getByRole("button", { name: /Google/ })).toHaveCount(0);
  await expect(site.getByText("I want to sell vehicles")).toHaveCount(0);
  await site.getByRole("checkbox").last().check();
  await site.getByRole("button", { name: "Create account" }).click();
  await expect(site).toHaveURL(`${address}/account`, { timeout: 20_000 });

  // The email comes in the dealer's name and leads back to the dealer's site.
  const mail = await confirmationEmail(site.request, email);
  expect(mail.from).toBe(storeName);
  expect(mail.link.startsWith(`${address}/verify-email?token=`)).toBe(true);
  await site.goto(mail.link);
  await expect(site.getByRole("heading", { name: /confirmed/i })).toBeVisible({ timeout: 15_000 });

  // Pre-order, save and message: each lands on the customer's own pages on the site.
  await site.goto(`${address}/vehicles/${ad.slug}`);
  await site.getByRole("region", { name: "Pre-order" }).getByRole("button", { name: "Pre-order this vehicle" }).click();
  await expect(site.getByRole("dialog").getByLabel("Your phone number")).toHaveValue("077 555 1212");
  await site.getByRole("dialog").getByRole("button", { name: "Register" }).click();
  await expect(site).toHaveURL(new RegExp(`^${address}/account/preorders/[\\w-]+$`), { timeout: 20_000 });
  await expect(site.getByRole("list", { name: "Progress" }).getByRole("listitem").first()).toContainText("Registered");

  await site.goto(`${address}/vehicles/${ad.slug}`);
  await site.getByRole("button", { name: "Save this ad" }).click();
  await expect(site.getByRole("button", { name: "Remove from saved" })).toBeVisible();
  await site.getByRole("button", { name: "Message us" }).click();
  await site.getByRole("dialog").getByRole("button", { name: "Send message" }).click();
  await expect(site).toHaveURL(new RegExp(`^${address}/account/messages/[\\w-]+$`), { timeout: 20_000 });
  await site.goto(`${address}/account/saved`);
  await expect(site.getByRole("article").getByRole("link", { name: `Kia EV6 ${word}` }))
    .toHaveAttribute("href", `/vehicles/${ad.slug}`);

  // The dealer, on MarketWave, sees the customer came from the website and answers.
  await dealer.goto(`/seller/preorders/${ad.id}`);
  const person = dealer.getByRole("list", { name: "People registered" }).getByRole("listitem").filter({ hasText: "Dilani" });
  await expect(person.getByText("Website", { exact: true })).toBeVisible({ timeout: 20_000 });
  await dealer.goto("/messages");
  await dealer.getByRole("link", { name: /Dilani/ }).click();
  await expect(dealer.getByRole("heading", { name: /Dilani/ }).getByText("Website", { exact: true })).toBeVisible();
  await dealer.getByRole("textbox", { name: /message/i }).fill("Yes, it lands next month");
  await dealer.keyboard.press("Enter");

  await site.goto(`${address}/account/messages`);
  await site.getByRole("complementary", { name: "Inbox" }).getByRole("link", { name: new RegExp(storeName) }).click();
  await expect(site.getByText("Yes, it lands next month")).toBeVisible({ timeout: 20_000 });

  // The account is the dealer's own: MarketWave doesn't know it.
  const marketwave = await site.request.post(`${API}/api/v1/auth/login`, { data: { email, password: "Kandy-Lake-2026" } });
  expect(marketwave.status()).toBe(401);

  await Promise.all([dealerContext.close(), siteContext.close()]);
});

test("a MarketWave account doesn't sign in on a dealer's site", async ({ browser }) => {
  test.setTimeout(120_000);
  const context = await browser.newContext();
  const page = await context.newPage();
  const { email } = await verifiedSeller(page);
  const stores = await (await page.request.get(`${API}/api/v1/stores?limit=1`)).json();
  test.skip(stores.length === 0, "needs a published dealer site");

  await page.goto(`http://${stores[0].handle}.localhost:3000/login`);
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill("Kandy-Lake-2026");
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await expect(page.getByText("Email or password is incorrect")).toBeVisible({ timeout: 15_000 });
  await context.close();
});
