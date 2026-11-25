import { expect, test, type Page } from "@playwright/test";
import { API, accessToken, adminToken, backendUp, uniqueWord, verifiedSeller } from "./support";

/**
 * Stations against the real stack: an owner lists a station and an admin approves it; a
 * visitor finds it, books a time and the owner accepts; the customer reviews it and the
 * owner replies; an offer shows on its page.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "several browsers side by side; one viewport is enough");

async function listStation(owner: Page, name: string) {
  await owner.goto("/account/stations/new");
  await owner.getByLabel("Name", { exact: true }).fill(name);
  // Option cards: the label is what people click (the box itself is visually hidden).
  for (const type of [/^Service/, /^Wash/]) {
    await owner.locator("label", { has: owner.getByRole("checkbox", { name: type }) }).click();
    await expect(owner.getByRole("checkbox", { name: type })).toBeChecked();
  }
  await owner.getByLabel("Phone", { exact: true }).fill("081 222 3333");
  await owner.getByLabel("Address").fill("No. 12, Peradeniya Road");
  // The pin: find the town on the map; the town fills in too.
  await owner.getByLabel("Find a town on the map").fill("Kandy");
  await owner.getByRole("option", { name: /^Kandy/ }).first().click();
  await expect(owner.getByLabel("Town", { exact: true })).toHaveValue("Kandy");
  await expect(owner.getByText(/^Pin at 7\./)).toBeVisible();
  await owner.getByRole("button", { name: "Add a service" }).click();
  await owner.getByLabel("Service", { exact: true }).fill("Full service");
  await owner.getByLabel("Price (Rs)").fill("12500");
  // Open every day, so tomorrow always has times.
  await owner.getByRole("checkbox", { name: "Sunday" }).check();
  await owner.getByRole("button", { name: "Send for approval" }).click();
  await expect(owner).toHaveURL(/\/account\/stations\/(?!new$)[\w-]+$/, { timeout: 30_000 });
  await expect(owner.getByText(/Waiting for an admin/)).toBeVisible({ timeout: 20_000 });
  return owner.url().split("/").pop()!;
}

test("an owner lists a station, a visitor books it and reviews it", async ({ browser }) => {
  test.setTimeout(240_000);
  const [ownerContext, customerContext, visitorContext] = await Promise.all([browser.newContext(), browser.newContext(), browser.newContext()]);
  const owner = await ownerContext.newPage();
  const customer = await customerContext.newPage();
  const visitor = await visitorContext.newPage();
  const word = uniqueWord();
  const name = `Hill Country Motors ${word}`;

  await verifiedSeller(owner, { firstName: "Kamal" });
  const id = await listStation(owner, name);

  // Not on the finder until an admin approves it; its page is a preview for the owner only.
  const slug = (await (await owner.request.get(`${API}/api/v1/stations/${id}/manage`, {
    headers: { Authorization: `Bearer ${await accessToken(owner.request)}` },
  })).json()).slug as string;
  await visitor.goto(`/stations/${slug}`);
  await expect(visitor.getByText("Station not found")).toBeVisible();

  const admin = { Authorization: `Bearer ${await adminToken()}` };
  const pending = await (await owner.request.get(`${API}/api/v1/stations/admin/pending`, { headers: admin })).json();
  expect(pending.map((station: { id: string }) => station.id)).toContain(id);
  expect((await owner.request.post(`${API}/api/v1/stations/admin/${id}/approve`, { headers: admin })).ok()).toBe(true);

  // A visitor finds it by name and opens its page.
  await visitor.goto(`/stations/service?q=${word}`);
  const card = visitor.getByRole("article").filter({ hasText: name });
  await expect(card).toBeVisible();
  await card.getByRole("link", { name }).click();
  await expect(visitor.getByRole("heading", { level: 1, name })).toBeVisible();
  await expect(visitor.getByRole("region", { name: "Services and prices" }).getByText("Full service")).toBeVisible();
  await expect(visitor.getByRole("link", { name: "Get directions" })).toHaveAttribute("href", /google\.com\/maps\/dir/);

  // A signed-in customer books tomorrow's first free time.
  await verifiedSeller(customer, { firstName: "Nimal" });
  await customer.goto(`/stations/${slug}`);
  await customer.getByRole("button", { name: "Book a time" }).click();
  const dialog = customer.getByRole("dialog");
  await dialog.getByLabel("Service").selectOption({ index: 1 });
  await dialog.getByRole("button", { name: /^Tomorrow/ }).click();
  await dialog.getByRole("radiogroup", { name: "Times" }).getByRole("radio").first().click();
  await dialog.getByLabel("Note for the station (optional)").fill("Grey Aqua");
  await dialog.getByRole("button", { name: "Send request" }).click();
  await expect(customer.getByText("Request sent")).toBeVisible();

  // The owner accepts it from the bookings tab.
  await owner.goto(`/account/stations/${id}/bookings`);
  const request = owner.getByRole("list", { name: "Bookings" }).getByRole("listitem").filter({ hasText: "Nimal" });
  await expect(request.getByText("New request")).toBeVisible({ timeout: 20_000 });
  await expect(request.getByText("Grey Aqua")).toBeVisible();
  await request.getByRole("button", { name: "Accept" }).click();
  await owner.getByRole("dialog").getByLabel("Message (optional)").fill("Bay 2, please");
  await owner.getByRole("dialog").getByRole("button", { name: "Accept" }).click();
  await expect(owner.getByText(/Booking confirmed/)).toBeVisible();

  // The customer sees it confirmed, with the owner's message, and hears about it.
  await customer.goto("/account/bookings");
  const booking = customer.getByRole("list", { name: "Bookings" }).getByRole("listitem").filter({ hasText: name });
  await expect(booking.getByText("Confirmed")).toBeVisible();
  await expect(booking.getByText("Bay 2, please")).toBeVisible();
  await expect(async () => {
    await customer.goto("/account/notifications");
    await expect(customer.getByText(`Booking confirmed at ${name}`)).toBeVisible({ timeout: 5_000 });
  }).toPass({ timeout: 30_000 });

  // The customer reviews it; the owner replies.
  await customer.goto(`/stations/${slug}`);
  await customer.getByRole("button", { name: "Write a review" }).click();
  await customer.getByRole("radio", { name: "4 stars" }).click();
  await customer.getByLabel("What was it like? (optional)").fill("Quick and honest");
  await customer.getByRole("button", { name: "Post review" }).click();
  await expect(customer.getByText("Thanks for your review")).toBeVisible();
  await expect(customer.getByRole("list", { name: "Reviews" }).getByText("Quick and honest")).toBeVisible();

  await owner.goto(`/account/stations/${id}/reviews`);
  const review = owner.getByRole("list", { name: "Reviews" }).getByRole("listitem").filter({ hasText: "Quick and honest" });
  await review.getByRole("button", { name: "Reply" }).click();
  await owner.getByLabel("Your reply").fill("Thank you, Nimal!");
  await owner.getByRole("button", { name: "Post reply" }).click();
  await expect(review.getByText("Thank you, Nimal!")).toBeVisible();

  // An offer shows on the page, and the finder can show only stations with offers.
  await owner.goto(`/account/stations/${id}/offers`);
  await owner.getByRole("button", { name: "New offer" }).click();
  await owner.getByRole("dialog").getByLabel("Title").fill("Free wash with every service");
  await owner.getByRole("dialog").getByRole("button", { name: "Add offer" }).click();
  await expect(owner.getByRole("list", { name: "Offers" }).getByText("Running")).toBeVisible();

  await visitor.goto(`/stations/${slug}`);
  await expect(visitor.getByRole("region", { name: "Offers" }).getByText("Free wash with every service")).toBeVisible();
  await expect(visitor.getByText("Thank you, Nimal!")).toBeVisible();
  await visitor.goto(`/stations/service?q=${word}&offers=1`);
  await expect(visitor.getByRole("article").filter({ hasText: name })).toBeVisible();

  await Promise.all([ownerContext.close(), customerContext.close(), visitorContext.close()]);
});
