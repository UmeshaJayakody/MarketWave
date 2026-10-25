import { expect, test } from "@playwright/test";
import { API, accessToken, adminToken, backendUp, uniqueWord, verifiedSeller } from "./support";

/**
 * Rentals against the real stack: an owner makes a profile and lists a vehicle, an admin
 * approves it, a renter finds it, picks days with the owner's driver and messages the owner;
 * the owner accepts and records the deposit, and the days show as taken.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "several browsers side by side; one viewport is enough");

const DAY = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short", year: "numeric" });

/** The 3rd and 5th of next month, as the calendar labels them ("3 Nov 2026"). */
function nextMonthDays(): [string, string] {
  const now = new Date();
  const third = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 1, 3));
  const fifth = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 1, 5));
  return [DAY.format(third), DAY.format(fifth)];
}

test("an owner rents out a vehicle and a renter books it with the driver", async ({ browser }) => {
  test.setTimeout(240_000);
  const [ownerContext, renterContext] = await Promise.all([browser.newContext(), browser.newContext()]);
  const owner = await ownerContext.newPage();
  const renter = await renterContext.newPage();
  const word = uniqueWord();
  const title = `Toyota Axio ${word}`;

  // The owner's profile first, then the vehicle.
  await verifiedSeller(owner, { firstName: "Kamal" });
  await owner.goto("/account/rentals");
  await owner.getByLabel("Your name").fill(`Kamal Rentals ${word}`);
  await owner.getByLabel("Phone", { exact: true }).fill("081 222 3333");
  await owner.getByLabel("Find a town on the map").fill("Kandy");
  await owner.getByRole("option", { name: /^Kandy/ }).first().click();
  await expect(owner.getByLabel("Town", { exact: true })).toHaveValue("Kandy");
  await owner.getByRole("button", { name: "Create profile" }).click();
  await expect(owner.getByText("No vehicles yet")).toBeVisible({ timeout: 20_000 });

  await owner.getByRole("link", { name: "Add a vehicle" }).first().click();
  await owner.getByLabel("Title").fill(title);
  await owner.getByLabel("Make").fill("Toyota");
  await owner.getByLabel("Model").fill("Axio");
  await owner.getByLabel("A day (Rs)").fill("8000");
  await owner.getByLabel("Deposit (Rs, optional)").fill("25000");
  await owner.locator("label", { has: owner.getByRole("radio", { name: /^Either/ }) }).click();
  await owner.getByLabel("Driver, a day (Rs)").fill("3500");
  await owner.getByRole("button", { name: "Send for approval" }).click();
  await expect(owner).toHaveURL(/\/account\/rentals\/vehicles\/(?!new$)[\w-]+$/, { timeout: 30_000 });
  await expect(owner.getByText(/Waiting for an admin/)).toBeVisible({ timeout: 20_000 });
  const id = owner.url().split("/").pop()!;

  const admin = { Authorization: `Bearer ${await adminToken()}` };
  expect((await owner.request.post(`${API}/api/v1/rentals/admin/${id}/approve`, { headers: admin })).ok()).toBe(true);
  const slug = (await (await owner.request.get(`${API}/api/v1/rentals/vehicles/${id}/manage`, {
    headers: { Authorization: `Bearer ${await accessToken(owner.request)}` },
  })).json()).slug as string;

  // A renter finds it, picks two days next month with the owner's driver, and sees the price.
  await verifiedSeller(renter, { firstName: "Nimal" });
  await renter.goto(`/rentals?q=${word}`);
  await renter.getByRole("article").filter({ hasText: title }).getByRole("link", { name: title }).click();
  await expect(renter.getByRole("heading", { level: 1, name: title })).toBeVisible();
  await renter.getByRole("button", { name: "Choose your days" }).click();
  const dialog = renter.getByRole("dialog");
  await dialog.getByText("With the owner's driver", { exact: true }).click();
  await expect(dialog.getByRole("radio", { name: /^With the owner's driver/ })).toBeChecked();
  await dialog.getByRole("button", { name: "Next month" }).click();
  const [from, to] = nextMonthDays();
  await dialog.getByRole("button", { name: from, exact: true }).click();
  await dialog.getByRole("button", { name: to, exact: true }).click();
  await expect(dialog.getByText(/23,000/)).toBeVisible();
  await dialog.getByLabel("Message for the owner (optional)").fill("Family trip to Ella");
  await dialog.getByRole("button", { name: "Send request" }).click();
  await expect(renter.getByText("Request sent")).toBeVisible();

  // The renter messages the owner about it.
  await renter.goto(`/rentals/${slug}`);
  await renter.getByRole("button", { name: "Message the owner" }).click();
  await renter.getByRole("dialog").getByRole("button", { name: "Send message" }).click();
  await expect(renter).toHaveURL(/\/messages\/[\w-]+$/, { timeout: 20_000 });
  // The conversation's header links to the vehicle (the inbox row says "Rental" too).
  await expect(renter.getByRole("link", { name: new RegExp(`^${title}`) })).toHaveAttribute("href", `/rentals/${slug}`);

  // The owner accepts and records the deposit.
  await owner.goto("/account/rentals/requests");
  const request = owner.getByRole("list", { name: "Requests" }).getByRole("listitem").filter({ hasText: "Family trip to Ella" });
  await expect(request.getByText("New request")).toBeVisible({ timeout: 20_000 });
  await request.getByRole("button", { name: "Accept" }).click();
  await owner.getByRole("dialog").getByRole("button", { name: "Accept" }).click();
  await expect(owner.getByText(/Rental confirmed/)).toBeVisible();
  await request.getByRole("button", { name: "Record deposit" }).click();
  await owner.getByRole("dialog").getByRole("button", { name: "Record deposit" }).click();
  await expect(request.getByText(/deposit of Rs\s25,000 paid/)).toBeVisible();

  // The renter sees it confirmed with the deposit; the days show as taken to everyone.
  await renter.goto("/account/rental-bookings");
  const rental = renter.getByRole("list", { name: "Rentals" }).getByRole("listitem").filter({ hasText: title });
  await expect(rental.getByText("Confirmed")).toBeVisible();
  await expect(rental.getByText(/Deposit of Rs\s25,000 recorded/)).toBeVisible();
  await renter.goto(`/rentals/${slug}`);
  const freeDays = renter.getByRole("region", { name: "Free days" });
  await freeDays.getByRole("button", { name: "Next month" }).click();
  await expect(freeDays.getByLabel(`${from}, taken`)).toBeVisible();

  await Promise.all([ownerContext.close(), renterContext.close()]);
});
