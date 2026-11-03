import { expect, test, type APIRequestContext } from "@playwright/test";
import { API, accessToken, adminToken, backendUp, uniqueWord, verifiedSeller } from "./support";

/**
 * The trip planner against the real stack: an operator's bus with its crew (set up through the
 * API, then approved), a traveller who plans a trip day by day, asks the bus, gets the
 * operator's price for the whole trip and confirms it; the bus's calendar fills.
 */
test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "several browsers side by side; one viewport is enough");

const KANDY = { latitude: 7.2906, longitude: 80.6337 };
const DAY = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short", year: "numeric" });

/** The 10th and 12th of next month: as "2026-11-10" for inputs and "10 Nov 2026" as the calendar labels them. */
function tripDays() {
  const now = new Date();
  const day = (n: number) => new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 1, n));
  const iso = (date: Date) => date.toISOString().slice(0, 10);
  return { from: iso(day(10)), to: iso(day(12)), firstLabel: DAY.format(day(10)) };
}

/** The operator's profile, a driver and a conductor, and a bus with them, approved by an admin. */
async function approvedBus(request: APIRequestContext, word: string): Promise<{ id: string; slug: string; name: string }> {
  const auth = { Authorization: `Bearer ${await accessToken(request)}` };
  const ok = async (response: Promise<import("@playwright/test").APIResponse>) => {
    const answer = await response;
    expect(answer.ok(), await answer.text()).toBe(true);
    return answer.status() === 204 ? null : answer.json();
  };
  await ok(request.put(`${API}/api/v1/rentals/host`, {
    headers: auth, data: { name: `Hill Country Tours ${word}`, kind: "BUSINESS", phone: "081 222 3333", city: "Kandy", ...KANDY },
  }));
  const driver = await ok(request.post(`${API}/api/v1/rentals/crew`, {
    headers: auth,
    data: { role: "DRIVER", name: "Sunil Perera", yearsExperience: 22, busYears: 15, licenceClass: "D1", accidentFreeYears: 12,
      firstAidTrained: false, languages: "Sinhala, English", regions: "Hill country" },
  }));
  const conductor = await ok(request.post(`${API}/api/v1/rentals/crew`, {
    headers: auth, data: { role: "CONDUCTOR", name: "Ruwan Silva", yearsExperience: 9, firstAidTrained: true, languages: "Sinhala, Tamil" },
  }));
  const name = `Hill Rider ${word}`;
  const bus = await ok(request.post(`${API}/api/v1/rentals/trip-buses`, {
    headers: auth,
    data: { name, make: "Mitsubishi", model: "Rosa", year: 2019, seats: 29, layout: "2x2", amenities: ["AIR_CONDITIONING", "RECLINING_SEATS"],
      photos: [], city: "Kandy", ...KANDY, perKmRate: 180, minKmPerDay: 100, crewAllowance: 6000, driverId: driver.id, conductorId: conductor.id },
  }));
  const admin = { Authorization: `Bearer ${await adminToken()}` };
  await ok(request.post(`${API}/api/v1/rentals/admin/trip-buses/${bus.id}/approve`, { headers: admin }));
  return { id: bus.id, slug: bus.slug, name };
}

test("a traveller plans a trip, asks a bus with its crew and confirms the operator's price", async ({ browser }) => {
  test.setTimeout(300_000);
  const [operatorContext, travellerContext] = await Promise.all([browser.newContext(), browser.newContext()]);
  const operator = await operatorContext.newPage();
  const traveller = await travellerContext.newPage();
  const word = uniqueWord();
  const title = `Office trip ${word}`;
  const { from, to, firstLabel } = tripDays();

  await verifiedSeller(operator, { firstName: "Kamal" });
  const bus = await approvedBus(operator.request, word);

  // The traveller plans the trip: the group, the days, the pickup, and the schedule day by day.
  await verifiedSeller(traveller, { firstName: "Nimal" });
  await traveller.goto("/account/trips/new");
  await traveller.getByLabel("Name").fill(title);
  await traveller.getByLabel("People going").fill("20");
  await traveller.getByLabel("First day").fill(from);
  await traveller.getByLabel("Last day").fill(to);
  await traveller.getByLabel("Find a town on the map").fill("Colombo");
  await traveller.getByRole("option", { name: /^Colombo/ }).first().click();
  await expect(traveller.getByLabel("Place", { exact: true }).first()).toHaveValue(/Colombo/);
  const schedule = traveller.getByRole("list", { name: "Schedule" });
  const dayOne = schedule.getByRole("listitem").filter({ hasText: "Day 1" });
  await dayOne.getByRole("button", { name: "Add a stop" }).click();
  await dayOne.getByRole("combobox", { name: "Place" }).fill("Kandy");
  await traveller.getByRole("listbox", { name: "Towns" }).getByRole("option", { name: /^Kandy/ }).first().click();
  await dayOne.getByLabel("Note (optional)").fill("Temple of the Tooth");
  await dayOne.getByLabel("Night").check();
  await expect(traveller.getByText(/About \d+ km there and back/)).toBeVisible();
  await traveller.getByRole("button", { name: "Save and find a bus" }).click();
  await expect(traveller).toHaveURL(/\/account\/trips\/(?!new$)[\w-]+$/, { timeout: 30_000 });
  const tripId = traveller.url().split("/").pop()!;
  await expect(traveller.getByRole("heading", { name: title })).toBeVisible();
  await expect(traveller.getByRole("list", { name: "Schedule" }).getByText("Temple of the Tooth")).toBeVisible();

  // It finds the bus, reads about its crew, and asks it for this trip.
  await traveller.goto(`/trips/buses/${bus.slug}?trip=${tripId}`);
  await expect(traveller.getByRole("heading", { level: 1, name: bus.name })).toBeVisible();
  const crew = traveller.getByRole("region", { name: "The crew" });
  await expect(crew.getByText("Sunil Perera")).toBeVisible();
  await expect(crew.getByText("D1")).toBeVisible();
  await expect(crew.getByText("First aid trained")).toBeVisible();
  await traveller.getByRole("button", { name: "Ask for your trip" }).first().click();
  const ask = traveller.getByRole("dialog");
  await expect(ask.getByRole("radio", { name: new RegExp(`^${title}`) })).toBeChecked();
  await ask.getByLabel("Your phone").fill("077 765 4321");
  await ask.getByLabel("Anything else? (optional)").fill("Two elders in the group");
  await ask.getByRole("button", { name: "Ask for a price" }).click();
  await expect(traveller).toHaveURL(new RegExp(`/account/trips/${tripId}$`), { timeout: 20_000 });
  const asked = traveller.getByRole("list", { name: "Requests" }).getByRole("listitem").filter({ hasText: bus.name });
  await expect(asked.getByText("Waiting for a price")).toBeVisible();

  // The operator sees the whole schedule and sends a price.
  await operator.goto("/account/rentals/trip-requests");
  await operator.getByRole("list", { name: "Trip requests" }).getByRole("link", { name: new RegExp(title) }).click();
  await expect(operator.getByRole("heading", { name: title })).toBeVisible();
  await expect(operator.getByText("Night here")).toBeVisible();
  await expect(operator.getByText(/“Two elders in the group”/)).toBeVisible();
  await operator.getByLabel("Price for the whole trip (Rs)").fill("95000");
  await operator.getByLabel("What it includes (optional)").fill("fuel, tolls and the crew's rooms");
  await operator.getByRole("button", { name: "Send the price" }).click();
  await expect(operator.getByText(/Price sent/).first()).toBeVisible();

  // The traveller confirms it: the bus is booked for the trip's days.
  await traveller.reload();
  await expect(asked.getByText(/95,000/)).toBeVisible({ timeout: 30_000 });
  await asked.getByRole("button", { name: "Confirm this price" }).click();
  await traveller.getByRole("dialog").getByRole("button", { name: "Book the bus" }).click();
  await expect(asked.getByText("Booked")).toBeVisible({ timeout: 20_000 });
  await traveller.goto("/account/trips");
  await expect(traveller.getByRole("list", { name: "Trips" }).getByRole("listitem").filter({ hasText: title }).getByText("Bus booked")).toBeVisible();

  // Everyone sees the days taken on the bus's calendar.
  await traveller.goto(`/trips/buses/${bus.slug}`);
  const booked = traveller.getByRole("region", { name: "Booked days" });
  await booked.getByRole("button", { name: "Next month" }).click();
  await expect(booked.getByLabel(`${firstLabel}, taken`)).toBeVisible();

  // The traveller messages the operator from the trip.
  await traveller.goto(`/account/trips/${tripId}`);
  await asked.getByRole("button", { name: "Message" }).click();
  await expect(traveller).toHaveURL(/\/messages\/[\w-]+$/, { timeout: 20_000 });
  await expect(traveller.getByRole("link", { name: new RegExp(`^${bus.name}`) })).toHaveAttribute("href", `/trips/buses/${bus.slug}`);

  await Promise.all([operatorContext.close(), travellerContext.close()]);
});
